export type CsvValue = string | number | null

/** Excel en español espera punto y coma entre columnas, porque la coma es el separador decimal. */
const SEPARATOR = ';'
/** Sin esta marca, Excel no reconoce UTF-8 y muestra mal los acentos. */
const BYTE_ORDER_MARK = '\uFEFF'

export const toCsv = (rows: CsvValue[][]) =>
  rows.map((row) => `${row.map(formatCell).join(SEPARATOR)}\r\n`).join('')

export function downloadCsv(fileName: string, content: string) {
  const url = URL.createObjectURL(new Blob([BYTE_ORDER_MARK, content], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.click()
  URL.revokeObjectURL(url)
}

function formatCell(value: CsvValue): string {
  if (value === null) return ''
  if (typeof value === 'number') return String(value).replace('.', ',')
  const text = neutralizeFormula(value)
  return /[;"\r\n]/.test(text) ? `"${text.replaceAll('"', '""')}"` : text
}

/** Una planilla ejecuta como fórmula el texto que empieza así, aunque lo haya escrito otro usuario. */
const neutralizeFormula = (text: string) => (/^\s*[=+\-@]/.test(text) ? `'${text}` : text)
