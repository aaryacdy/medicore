import { FormControl, FormGroup } from '@angular/forms';
import { timeRangeValidator } from '../../features/doctors/doctor-form/doctor-form';
import { gmcNumber, pastDate, phoneNumber, strongPassword } from './medicore.validators';

/** Validators are pure functions → tested directly, no component needed. */
describe('MediCore validators', () => {
  describe('phoneNumber', () => {
    it.each(['07700 900123', '+44 20 7946 0101', '(020) 7946-0101'])('accepts %s', (value) => {
      expect(phoneNumber(new FormControl(value))).toBeNull();
    });

    it.each(['abc', '12345', '07700#900123'])('rejects %s', (value) => {
      expect(phoneNumber(new FormControl(value))).toEqual({ phoneNumber: true });
    });

    it('treats empty as valid (required is a separate rule)', () => {
      expect(phoneNumber(new FormControl(''))).toBeNull();
    });
  });

  describe('pastDate', () => {
    it('accepts yesterday', () => {
      const yesterday = new Date();
      yesterday.setDate(yesterday.getDate() - 1);
      expect(pastDate(new FormControl(yesterday))).toBeNull();
    });

    it('rejects today and the future', () => {
      expect(pastDate(new FormControl(new Date()))).toEqual({ pastDate: true });
      expect(pastDate(new FormControl(new Date(2999, 0, 1)))).toEqual({ pastDate: true });
    });
  });

  describe('strongPassword', () => {
    const control = (value: string) => new FormControl(value, strongPassword);

    it('requires letters AND numbers and at least 8 characters', () => {
      expect(control('Secure123').valid).toBe(true);
      expect(control('short1').valid).toBe(false);
      expect(control('onlyletters').valid).toBe(false);
      expect(control('12345678').valid).toBe(false);
    });
  });

  it('gmcNumber requires exactly 7 digits', () => {
    expect(gmcNumber(new FormControl('7000001'))).toBeNull();
    expect(gmcNumber(new FormControl('700001'))).not.toBeNull();
    expect(gmcNumber(new FormControl('70000A1'))).not.toBeNull();
  });

  it('timeRangeValidator (cross-field) flags "from" after "to"', () => {
    const group = new FormGroup(
      { availableFrom: new FormControl('17:00'), availableTo: new FormControl('09:00') },
      { validators: timeRangeValidator },
    );
    expect(group.hasError('timeRange')).toBe(true);
    group.controls.availableFrom.setValue('08:00');
    expect(group.hasError('timeRange')).toBe(false);
  });
});
