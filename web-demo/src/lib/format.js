// Dates, CSV and other small formatting helpers.

const dateTime = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });

export function formatDate(iso) {
  return iso ? dateTime.format(new Date(iso)) : '';
}

/** "in 3 days", "in 5 hours", "2 days ago". */
export function relative(iso, now = Date.now()) {
  const minutes = Math.round((new Date(iso).getTime() - now) / 60000);
  const size = Math.abs(minutes);
  const [amount, unit] = size >= 2880 ? [Math.round(size / 1440), 'day'] : size >= 120 ? [Math.round(size / 60), 'hour'] : [size, 'minute'];
  const text = `${amount} ${unit}${amount === 1 ? '' : 's'}`;
  return minutes >= 0 ? `in ${text}` : `${text} ago`;
}

/** An ISO date as the value of an <input type="datetime-local">, in the browser's time zone. */
export function toLocalInput(iso) {
  if (!iso) return '';
  const date = new Date(iso);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function fromLocalInput(value) {
  return value ? new Date(value).toISOString() : null;
}

/**
 * One CSV cell, like the Java app's Csv.escape: quotes values with commas, quotes or line breaks,
 * and defuses "CSV injection" (a cell starting with = + - @ is a formula in Excel, so a student
 * named "=HYPERLINK(...)" could otherwise plant a link in the lecturer's spreadsheet).
 */
export function csvCell(value) {
  let text = value === null || value === undefined ? '' : String(value);
  if (text && '=+-@\t\r'.includes(text[0]) && !/^-?\d+(\.\d+)?$/.test(text)) text = `'${text}`;
  if (/[",\n\r]/.test(text)) text = `"${text.replaceAll('"', '""')}"`;
  return text;
}

export function toCsv(rows) {
  return rows.map((row) => row.map(csvCell).join(',')).join('\r\n') + '\r\n';
}

export function download(filename, text, type = 'text/csv;charset=utf-8') {
  // The byte-order mark makes Excel read the file as UTF-8 (names with accents stay correct).
  const blob = new Blob(['﻿', text], { type });
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.append(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(link.href), 1000);
}

export const STATUS_LABELS = {
  GRADING: 'Being graded',
  COMPLETED: 'Graded',
  COMPILE_ERROR: 'Did not compile',
  SERVICE_ERROR: 'Grading failed',
};
