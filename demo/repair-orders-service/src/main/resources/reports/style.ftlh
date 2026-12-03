@page { size: A4; margin: 20mm; @bottom-center { font-family: "DejaVu Sans"; content: "Сторінка " counter(page) " з " counter(pages); } }
body { font-family: "DejaVu Sans"; font-size: 10pt; color: #202c35; }
h1 { font-size: 19pt; color: #153d54; font-weight: normal; }
.meta { color: #4d6573; font-size: 9pt; }
table { width: 100%; border-collapse: collapse; margin-top: 15px; -fs-table-paginate: paginate; }
thead { display: table-header-group; }
th, td { border: 1px solid #a7b9c1; padding: 6px; text-align: left; word-wrap: break-word; }
th { background-color: #dcebf0; font-weight: normal; }
tr { page-break-inside: avoid; }
.summary { margin-top: 14px; text-align: right; }
