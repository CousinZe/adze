#let project(title: "", subtitle: "", authors: (), author-cols: 3, body) = {
  // Set the document's basic properties.
  set document(author: authors.map(a => a.name), title: title)
  set page(numbering: "1", number-align: center)
  set text(lang: "en", font: ("Libertinus Serif"))

  // Set paragraph spacing.
  set par(spacing: 0.9em)
  set par(leading: 0.58em)
  show raw: set text(
    font: "Latin Modern Mono",
    size: 10pt,
    weight: 300,
    ligatures: false,
    features: (liga: 0,  dlig: 0, clig: 0, calt: 0, locl: 0),
  )
  show raw.where(block: true): block.with(inset: (left: 2em, top: 0.5em, bottom: 0.5em))

  show math.equation: text.with(font: ("Libertinus Math"))
  show math.equation.where(block: true): block.with(inset: (top: 0.5em, bottom: 0.5em))

  // Title row.
  align(center)[
    #block(text(weight: 700, 1.65em, title))
    #v(0.25em)
    #block(text(weight: 700, 1.2em, subtitle))
  ]

  // Author information.
  align(center, pad(
    top: 2em,
    bottom: 2em,
    x: 4em,
    grid(
      align: center,
      columns: (1fr,) * calc.min(author-cols, authors.len()),
      gutter: 1em,
      ..authors.map(author => align(center)[
        *#author.name* \
        #author.contrib \
        #author.affiliation
      ]),
    ),
  ))

  // Main body.
  set par(justify: true)
  show: columns.with(1)

  body
}

#let tm = text.with(font: ("Libertinus Serif", "Zhuque Fangsong (technical preview)"), style: "italic")
#let fangsong = text.with(font: ("Zhuque Fangsong (technical preview)"))
