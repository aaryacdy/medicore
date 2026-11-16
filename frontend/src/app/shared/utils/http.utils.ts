import { HttpParams } from '@angular/common/http';

/**
 * Builds HttpParams from a plain object, skipping null / undefined / empty-string values,
 * so `{ q: '', page: 0 }` becomes `?page=0` instead of `?q=&page=0`.
 */
export function toHttpParams(values: object): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== null && value !== undefined && value !== '') {
      params = params.set(key, String(value));
    }
  }
  return params;
}
