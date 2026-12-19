#!/usr/bin/env python3
"""Maven Central dependency fetcher for the Adze JetBrains IML project.

Zero third-party dependencies required (Python 3.10+ standard library only).
Resolves transitive Maven dependencies and BOMs, verifies SHA-1 checksums, downloads binary
and `-sources` JARs into `lib/<library>/`, purges stale JARs, and syncs `.idea/libraries/*.xml`.
"""

from __future__ import annotations

import argparse
from collections import deque
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import dataclass, field
import hashlib
import os
from pathlib import Path
import re
import shutil
import ssl
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

# ---------------------------------------------------------------------------
# Dependency configuration
# ---------------------------------------------------------------------------

DEFAULT_MAVEN_REPO = os.environ.get("ADZE_MAVEN_REPO", "https://repo1.maven.org/maven2")

# Global transitive dependency version overrides (groupId:artifactId -> version)
MANAGED_VERSIONS: dict[str, str] = {
    "org.jetbrains:annotations": "26.1.0",
}

# Project libraries mapped 1:1 to `.idea/libraries/<name>.xml` and `lib/<name>/`
LIBRARIES: dict[str, dict[str, object]] = {
    "annotations": {
        "deps": [
            "org.jetbrains:annotations:26.1.0",
        ],
    },
    "kala": {
        "deps": [
            "org.glavo.kala:kala-common:0.85.0",
        ],
        "exclude": {
            "org.jetbrains:annotations",
        },
    },
    "junit": {
        "deps": [
            "org.junit.jupiter:junit-jupiter:6.1.3",
            "org.junit.platform:junit-platform-launcher:6.1.3",
            "org.junit.platform:junit-platform-console:6.1.3",
        ],
    },
    "junit-console": {
        "deps": [
            "org.junit.platform:junit-platform-console-standalone:6.1.3",
        ],
        "idea_sync": False,
    },
}

ROOT_DIR = Path(__file__).resolve().parent
IDEA_LIBRARIES_DIR = ROOT_DIR / ".idea" / "libraries"
LIB_DIR = ROOT_DIR / "lib"
POM_CACHE_DIR = LIB_DIR / ".pom-cache"
LOCAL_M2_REPO = Path.home() / ".m2" / "repository"

POM_NS = "{http://maven.apache.org/POM/4.0.0}"
PROP_RE = re.compile(r"\$\{([^}]+)\}")


# ---------------------------------------------------------------------------
# Maven POM resolution & concurrent artifact download
# ---------------------------------------------------------------------------

@dataclass(frozen=True)
class Coordinate:
    group_id: str
    artifact_id: str
    version: str

    @property
    def ga(self) -> str:
        return f"{self.group_id}:{self.artifact_id}"

    @property
    def repo_dir(self) -> str:
        return f"{self.group_id.replace('.', '/')}/{self.artifact_id}/{self.version}"

    @property
    def jar_name(self) -> str:
        return f"{self.artifact_id}-{self.version}.jar"

    @property
    def sources_jar_name(self) -> str:
        return f"{self.artifact_id}-{self.version}-sources.jar"

    @property
    def pom_name(self) -> str:
        return f"{self.artifact_id}-{self.version}.pom"

    @staticmethod
    def parse(spec: str) -> Coordinate:
        parts = spec.strip().split(":")
        if len(parts) != 3 or not all(parts):
            raise ValueError(f"Expected 'groupId:artifactId:version', got '{spec}'")
        return Coordinate(parts[0], parts[1], parts[2])


@dataclass
class EffectivePom:
    coord: Coordinate
    properties: dict[str, str] = field(default_factory=dict)
    managed_versions: dict[str, str] = field(default_factory=dict)
    dependencies: list[tuple[str, str, str | None, str, bool, set[str]]] = field(
        default_factory=list
    )


def _strip_ns(tag: str) -> str:
    return tag[len(POM_NS):] if tag.startswith(POM_NS) else tag


def _child_text(elem: ET.Element, name: str) -> str | None:
    for child in elem:
        if _strip_ns(child.tag) == name and child.text:
            return child.text.strip()
    return None


def _child(elem: ET.Element, name: str) -> ET.Element | None:
    for child in elem:
        if _strip_ns(child.tag) == name:
            return child
    return None


def _http_get_bytes(url: str, *, allow_404: bool = False, retries: int = 4) -> bytes | None:
    last_err: Exception | None = None
    for attempt in range(retries):
        req = urllib.request.Request(url, headers={"User-Agent": "Adze-Deps-Fetcher/1.0"})
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                return resp.read()
        except urllib.error.HTTPError as exc:
            if allow_404 and exc.code == 404:
                return None
            if exc.code < 500 or attempt == retries - 1:
                raise RuntimeError(f"HTTP {exc.code} fetching {url}") from exc
            last_err = exc
        except (urllib.error.URLError, TimeoutError, ssl.SSLError, OSError) as exc:
            last_err = exc
            if attempt == retries - 1:
                break
        time.sleep(1.0 * (attempt + 1))
    raise RuntimeError(f"Network error fetching {url}: {last_err}") from last_err


def _sha1_file(path: Path) -> str:
    h = hashlib.sha1()
    with path.open("rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest().lower()


def _interpolate(value: str | None, props: dict[str, str], coord: Coordinate) -> str:
    if not value:
        return ""
    builtin = {
        "project.groupId": coord.group_id,
        "pom.groupId": coord.group_id,
        "project.artifactId": coord.artifact_id,
        "pom.artifactId": coord.artifact_id,
        "project.version": coord.version,
        "pom.version": coord.version,
    }
    result = value
    for _ in range(8):
        if "${" not in result:
            break

        def repl(match: re.Match[str]) -> str:
            key = match.group(1)
            if key in builtin:
                return builtin[key]
            return props.get(key, match.group(0))

        updated = PROP_RE.sub(repl, result)
        if updated == result:
            break
        result = updated
    return result


def _is_excluded(ga: str, exclusions: set[str]) -> bool:
    if "*:*" in exclusions or ga in exclusions:
        return True
    g, a = ga.split(":", 1)
    return f"{g}:*" in exclusions or f"*:{a}" in exclusions


class PomResolver:
    def __init__(self, maven_repo: str) -> None:
        self._maven_repo = maven_repo
        self._cache: dict[Coordinate, EffectivePom] = {}

    def load(self, coord: Coordinate) -> EffectivePom:
        if coord in self._cache:
            return self._cache[coord]

        POM_CACHE_DIR.mkdir(parents=True, exist_ok=True)
        pom_file = POM_CACHE_DIR / f"{coord.group_id}_{coord.artifact_id}_{coord.version}.pom"
        if not pom_file.is_file():
            m2_pom = LOCAL_M2_REPO / coord.repo_dir / coord.pom_name
            if m2_pom.is_file():
                shutil.copyfile(m2_pom, pom_file)
            else:
                url = f"{self._maven_repo}/{coord.repo_dir}/{coord.pom_name}"
                raw = _http_get_bytes(url)
                assert raw is not None
                pom_file.write_bytes(raw)

        root = ET.fromstring(pom_file.read_bytes())
        props: dict[str, str] = {}
        managed: dict[str, str] = {}

        parent_el = _child(root, "parent")
        if parent_el is not None:
            pg = _child_text(parent_el, "groupId")
            pa = _child_text(parent_el, "artifactId")
            pv = _child_text(parent_el, "version")
            if pg and pa and pv:
                parent_pom = self.load(Coordinate(pg, pa, pv))
                props.update(parent_pom.properties)
                managed.update(parent_pom.managed_versions)

        props_el = _child(root, "properties")
        if props_el is not None:
            for item in props_el:
                props[_strip_ns(item.tag)] = (item.text or "").strip()

        dep_mgmt_el = _child(root, "dependencyManagement")
        if dep_mgmt_el is not None:
            deps_el = _child(dep_mgmt_el, "dependencies")
            if deps_el is not None:
                bom_imports: list[Coordinate] = []
                direct_managed: list[tuple[str, str]] = []
                for dep_el in deps_el:
                    if _strip_ns(dep_el.tag) != "dependency":
                        continue
                    g = _interpolate(_child_text(dep_el, "groupId"), props, coord)
                    a = _interpolate(_child_text(dep_el, "artifactId"), props, coord)
                    v = _interpolate(_child_text(dep_el, "version"), props, coord)
                    dtype = _interpolate(_child_text(dep_el, "type") or "jar", props, coord)
                    scope = _interpolate(_child_text(dep_el, "scope") or "compile", props, coord)
                    if not (g and a and v):
                        continue
                    if dtype == "pom" and scope == "import":
                        bom_imports.append(Coordinate(g, a, v))
                    else:
                        direct_managed.append((f"{g}:{a}", v))

                for bom_coord in bom_imports:
                    bom_pom = self.load(bom_coord)
                    for ga, ver in bom_pom.managed_versions.items():
                        managed.setdefault(ga, ver)
                for ga, ver in direct_managed:
                    managed[ga] = ver

        parsed_deps: list[tuple[str, str, str | None, str, bool, set[str]]] = []
        deps_el = _child(root, "dependencies")
        if deps_el is not None:
            for dep_el in deps_el:
                if _strip_ns(dep_el.tag) != "dependency":
                    continue
                dtype = _interpolate(_child_text(dep_el, "type") or "jar", props, coord)
                if dtype not in ("jar", "bundle"):
                    continue
                g = _interpolate(_child_text(dep_el, "groupId"), props, coord)
                a = _interpolate(_child_text(dep_el, "artifactId"), props, coord)
                raw_v = _child_text(dep_el, "version")
                v = _interpolate(raw_v, props, coord) if raw_v else None
                scope = _interpolate(_child_text(dep_el, "scope") or "compile", props, coord)
                optional = (
                    _interpolate(_child_text(dep_el, "optional") or "false", props, coord).lower()
                    == "true"
                )
                exclusions: set[str] = set()
                excls_el = _child(dep_el, "exclusions")
                if excls_el is not None:
                    for ex_el in excls_el:
                        eg = _interpolate(_child_text(ex_el, "groupId") or "*", props, coord)
                        ea = _interpolate(_child_text(ex_el, "artifactId") or "*", props, coord)
                        exclusions.add(f"{eg}:{ea}")
                if g and a:
                    parsed_deps.append((g, a, v, scope, optional, exclusions))

        eff = EffectivePom(
            coord=coord,
            properties=props,
            managed_versions=managed,
            dependencies=parsed_deps,
        )
        self._cache[coord] = eff
        return eff

    def resolve_closure(
        self,
        roots: list[Coordinate],
        global_excludes: set[str],
    ) -> list[Coordinate]:
        resolved: dict[str, Coordinate] = {}
        expanded: set[tuple[Coordinate, frozenset[str]]] = set()
        root_gas = {r.ga for r in roots}
        queue: list[tuple[Coordinate, set[str]]] = [(c, set(global_excludes)) for c in roots]

        while queue:
            current, active_excludes = queue.pop(0)
            if _is_excluded(current.ga, active_excludes):
                continue

            pinned_version = MANAGED_VERSIONS.get(current.ga)
            if pinned_version and current.ga not in root_gas:
                current = Coordinate(current.group_id, current.artifact_id, pinned_version)

            selected = resolved.get(current.ga)
            if selected is not None:
                current = selected
            else:
                resolved[current.ga] = current

            expansion = (current, frozenset(active_excludes))
            if expansion in expanded:
                continue
            expanded.add(expansion)
            pom = self.load(current)

            for g, a, v, scope, optional, dep_excludes in pom.dependencies:
                if optional or scope not in ("compile", "runtime"):
                    continue
                ga = f"{g}:{a}"
                if _is_excluded(ga, active_excludes):
                    continue
                ver = MANAGED_VERSIONS.get(ga) or v or pom.managed_versions.get(ga)
                if not ver:
                    continue
                queue.append((Coordinate(g, a, ver), active_excludes | dep_excludes))

        return list(resolved.values())


def _download_verified(
    maven_repo: str,
    rel_path: str,
    dest: Path,
    *,
    optional: bool = False,
) -> tuple[str, bool]:
    url = f"{maven_repo}/{rel_path}"
    m2_file = LOCAL_M2_REPO / rel_path
    m2_sha1 = LOCAL_M2_REPO / f"{rel_path}.sha1"
    cache_identity = f"{maven_repo.rstrip('/')}\n{rel_path}"
    cache_key = hashlib.sha256(cache_identity.encode("utf-8")).hexdigest()
    cached_sha1 = POM_CACHE_DIR / f"{cache_key}.sha1"

    expected_sha1: str | None = None
    for sha1_candidate in (cached_sha1, m2_sha1):
        if sha1_candidate.is_file():
            token = sha1_candidate.read_text(encoding="ascii", errors="ignore").strip().split()
            if token and re.fullmatch(r"[0-9a-fA-F]{40}", token[0]):
                expected_sha1 = token[0].lower()
                break
    if expected_sha1 is None:
        sha1_raw = _http_get_bytes(f"{url}.sha1", allow_404=optional)
        if sha1_raw is not None:
            token = sha1_raw.decode("ascii", errors="ignore").strip().split()
            if token and re.fullmatch(r"[0-9a-fA-F]{40}", token[0]):
                expected_sha1 = token[0].lower()
                POM_CACHE_DIR.mkdir(parents=True, exist_ok=True)
                cached_sha1.write_text(expected_sha1, encoding="ascii")

    if expected_sha1 is None:
        payload = _http_get_bytes(url, allow_404=optional)
        if payload is None:
            return (dest.name, False)
        raise RuntimeError(f"Missing valid SHA-1 checksum for {url}")

    if dest.is_file() and _sha1_file(dest) == expected_sha1:
        return (dest.name, False)

    if m2_file.is_file() and _sha1_file(m2_file) == expected_sha1:
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(m2_file, dest)
        return (dest.name, True)

    payload = _http_get_bytes(url, allow_404=optional)
    if payload is None:
        return (dest.name, False)

    actual_sha1 = hashlib.sha1(payload).hexdigest().lower()
    if actual_sha1 != expected_sha1:
        raise RuntimeError(
            f"SHA-1 mismatch for {url}: expected {expected_sha1}, got {actual_sha1}"
        )

    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_suffix(dest.suffix + ".part")
    tmp.write_bytes(payload)
    tmp.replace(dest)
    return (dest.name, True)


def _write_idea_library_xml(lib_name: str) -> None:
    IDEA_LIBRARIES_DIR.mkdir(parents=True, exist_ok=True)
    xml_path = IDEA_LIBRARIES_DIR / f"{lib_name}.xml"
    content = (
        '<component name="libraryTable">\n'
        f'  <library name="{lib_name}">\n'
        "    <CLASSES>\n"
        f'      <root url="file://$PROJECT_DIR$/lib/{lib_name}/classes" />\n'
        "    </CLASSES>\n"
        "    <JAVADOC />\n"
        "    <SOURCES>\n"
        f'      <root url="file://$PROJECT_DIR$/lib/{lib_name}/sources" />\n'
        "    </SOURCES>\n"
        f'    <jarDirectory url="file://$PROJECT_DIR$/lib/{lib_name}/classes" recursive="false" />\n'
        f'    <jarDirectory url="file://$PROJECT_DIR$/lib/{lib_name}/sources"'
        ' recursive="false" type="SOURCES" />\n'
        "  </library>\n"
        "</component>\n"
    )
    if not xml_path.is_file() or xml_path.read_text(encoding="utf-8") != content:
        xml_path.write_text(content, encoding="utf-8", newline="\n")


def pull_dependencies(*, maven_repo: str, sync_idea_libs: bool = True) -> None:
    resolver = PomResolver(maven_repo.rstrip("/"))
    tasks: list[tuple[str, str, Path, bool]] = []
    expected_files: dict[Path, set[str]] = {}

    for lib_name, cfg in LIBRARIES.items():
        raw_deps = [Coordinate.parse(s) for s in cfg.get("deps", [])]  # type: ignore[arg-type]
        excludes = set(cfg.get("exclude", set()))  # type: ignore[arg-type]
        print(f"[{lib_name}] Resolving dependencies...")
        coords = resolver.resolve_closure(raw_deps, excludes)

        classes_dir = LIB_DIR / lib_name / "classes"
        sources_dir = LIB_DIR / lib_name / "sources"
        classes_dir.mkdir(parents=True, exist_ok=True)
        sources_dir.mkdir(parents=True, exist_ok=True)
        expected_files[classes_dir] = set()
        expected_files[sources_dir] = set()

        for c in coords:
            jar_dest = classes_dir / c.jar_name
            src_dest = sources_dir / c.sources_jar_name
            expected_files[classes_dir].add(c.jar_name)
            expected_files[sources_dir].add(c.sources_jar_name)
            tasks.append((lib_name, f"{c.repo_dir}/{c.jar_name}", jar_dest, False))
            tasks.append((lib_name, f"{c.repo_dir}/{c.sources_jar_name}", src_dest, True))

        if sync_idea_libs and cfg.get("idea_sync", True):
            _write_idea_library_xml(lib_name)

    downloaded = 0
    repo = maven_repo.rstrip("/")
    with ThreadPoolExecutor(max_workers=8) as pool:
        future_map = {
            pool.submit(_download_verified, repo, rel, dest, optional=opt): (lib_name, dest)
            for lib_name, rel, dest, opt in tasks
        }
        for fut in as_completed(future_map):
            lib_name, _ = future_map[fut]
            name, fetched = fut.result()
            if fetched:
                downloaded += 1
                print(f"  + [{lib_name}] {name}")

    removed = 0
    for folder, keep in expected_files.items():
        for existing in folder.glob("*.jar"):
            if existing.name not in keep:
                existing.unlink()
                removed += 1
                print(f"  - Removed stale {existing.relative_to(ROOT_DIR)}")

    print(
        f"Dependencies up to date ({len(tasks) // 2} artifacts across "
        f"{len(LIBRARIES)} libraries; {downloaded} downloaded, {removed} purged)."
    )


def main() -> None:
    parser = argparse.ArgumentParser(
        prog="adze.py",
        description="Pull and verify Maven Central dependencies for Adze.",
    )
    parser.add_argument(
        "--repo",
        default=DEFAULT_MAVEN_REPO,
        help=f"Maven repository base URL (default: {DEFAULT_MAVEN_REPO})",
    )
    parser.add_argument(
        "--no-idea-sync",
        action="store_true",
        help="Do not create/update .idea/libraries/*.xml descriptors",
    )
    args = parser.parse_args()
    pull_dependencies(maven_repo=args.repo, sync_idea_libs=not args.no_idea_sync)


if __name__ == "__main__":
    main()
