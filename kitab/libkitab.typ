// 供页眉使用的书名状态；单独预览章节时为 none
#let book-title = state("adze-book-title", none)

// 章节编号：一级为 "Chapter N"，其余为 "1.2" / "1.2.3"
#let heading-numbering(..nums) = {
  let nums = nums.pos()
  if nums.len() == 1 {
    "Chapter " + str(nums.at(0)) + " ·"
  } else {
    str(nums.slice(1).map(str).join(".")) + "."
  }
}

// ===== 共享版式（book 与 chapter 共用）=====
#let apply-style(body) = {
  set page(
    paper: "a4",
    margin: (x: 2.54cm, y: 2.54cm),
    numbering: "1",
    number-align: center,
    footer: context {
      align(center, text(size: 8pt, counter(page).display()))
    },
  )

  set text(size: 11pt, lang: "en", font: ("Libertinus Serif",))
  set par(justify: true, spacing: 0.9em, leading: 0.58em)
  show raw: set text(
    font: "Iosevka Term SS11",
    size: 9pt,
    weight: 400,
    ligatures: false,
    features: (liga: 0, dlig: 0, clig: 0, calt: 0, locl: 0),
  )
  show raw.where(block: true): block.with(inset: (left: 2em, top: 0.5em, bottom: 0.5em))
  show math.equation: text.with(font: ("Libertinus Math",))
  show math.equation.where(block: true): block.with(inset: (top: 0.5em, bottom: 0.5em))
  set heading(numbering: heading-numbering)
  show heading.where(level: 3): set heading(numbering: none)
  show heading.where(level: 1): set align(center)
  show figure.caption: set text(size: 9.5pt)
  show table.cell.where(y: 0): set text(weight: "bold")

  body
}

// ===== 全书模板 =====
#let book(
  title: none,
  subtitle: none,
  body,
) = {
  set document(title: title)

  apply-style({
    // ===== 扉页 =====
    page(numbering: none, header: none, footer: none)[
      #set align(center)

      #v(28%)
      #text(size: 24pt, weight: "bold")[#title]

      #text(size: 18pt)[#subtitle]
    ]
    pagebreak()


    counter(page).update(1)
    // ===== 目录 =====
    page(header: none, numbering: "i")[
      #set par(justify: false, first-line-indent: 0em)
      #align(center, text(size: 18pt, weight: "bold")[Contents])
      #v(1.2em)
      #outline(title: none, indent: 1.5em, depth: 2)
    ]
    pagebreak()

    counter(page).update(1)
    body
  })
}

// ===== 章节模板 =====
#let chapter(body) = {
  apply-style({
    pagebreak(weak: true)
    body
  })
}
