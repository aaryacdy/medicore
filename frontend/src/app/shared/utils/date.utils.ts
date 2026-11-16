/**
 * Date helpers.
 *
 * Why not `date.toISOString().slice(0, 10)`? toISOString() converts to UTC first, so
 * midnight on 12 Nov in London during British Summer Time would become 11 Nov.
 * We build the string from LOCAL date parts instead.
 */
export function toIsoDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

/** "2026-11-12" → Date at local midnight (avoids the UTC parsing of `new Date("2026-11-12")`). */
export function fromIsoDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}

/** "09:30:00" → "09:30" (Java's LocalTime is serialised with seconds). */
export function shortTime(value: string | null | undefined): string {
  return value ? value.slice(0, 5) : '';
}

export function todayIso(): string {
  return toIsoDate(new Date());
}
