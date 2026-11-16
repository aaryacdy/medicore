import { Pipe, PipeTransform } from '@angular/core';
import { shortTime } from '../utils/date.utils';

/**
 * A pipe transforms a value inside a template: {{ appointment.startTime | shortTime }}
 * "09:30:00" → "09:30". Pipes are "pure" by default: only re-run when the input changes.
 */
@Pipe({ name: 'shortTime' })
export class ShortTimePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return shortTime(value);
  }
}
