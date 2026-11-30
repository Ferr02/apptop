import { Pipe, PipeTransform } from '@angular/core';
import { formatDayAndTime } from '../i18n/dates';

/** When a vote or a nickname ends: day, month and time, as the chosen language writes them. */
@Pipe({ name: 'when', standalone: false })
export class WhenPipe implements PipeTransform {
  transform(value: string): string {
    return formatDayAndTime(value);
  }
}
