import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNativeDateAdapter } from '@angular/material/core';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { PatientService } from '../../../services/patient.service';
import { patient } from '../../../testing/test-data';
import { PatientForm } from './patient-form';

describe('PatientForm (reactive form validation)', () => {
  let fixture: ComponentFixture<PatientForm>;
  let component: PatientForm;
  const patientService = { create: vi.fn(), update: vi.fn(), getById: vi.fn() };
  const notifications = { success: vi.fn(), error: vi.fn() };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [PatientForm],
      providers: [
        provideRouter([]),
        provideNativeDateAdapter(),
        { provide: PatientService, useValue: patientService },
        { provide: NotificationService, useValue: notifications },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PatientForm);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  function fillValid(): void {
    component.form.setValue({
      firstName: '  Olivia ',
      lastName: 'Bennett',
      dateOfBirth: new Date(1990, 3, 12),
      gender: 'FEMALE',
      email: '',
      phone: '07700 900001',
      addressLine: '',
      city: 'London',
      postcode: 'E1 6AN',
      emergencyContactName: '',
      emergencyContactPhone: '',
    });
  }

  it('is in create mode without an id', () => {
    expect(component.isEdit()).toBe(false);
  });

  it('marks required fields as invalid when empty', () => {
    const c = component.form.controls;
    expect(c.firstName.hasError('required')).toBe(true);
    expect(c.lastName.hasError('required')).toBe(true);
    expect(c.dateOfBirth.hasError('required')).toBe(true);
    expect(c.gender.hasError('required')).toBe(true);
    expect(c.phone.hasError('required')).toBe(true);
  });

  it('rejects a future date of birth, a bad email and a bad phone', () => {
    const c = component.form.controls;
    c.dateOfBirth.setValue(new Date(2999, 0, 1));
    c.email.setValue('nope');
    c.phone.setValue('call me');
    expect(c.dateOfBirth.hasError('pastDate')).toBe(true);
    expect(c.email.hasError('email')).toBe(true);
    expect(c.phone.hasError('phoneNumber')).toBe(true);
  });

  it('does not submit an invalid form', () => {
    component.save();
    expect(patientService.create).not.toHaveBeenCalled();
    expect(component.form.controls.firstName.touched).toBe(true);
  });

  it('submits a valid form, trimming text and converting blanks to null and the date to ISO', () => {
    patientService.create.mockReturnValue(of(patient({ id: 42 })));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fillValid();

    component.save();

    expect(patientService.create).toHaveBeenCalledWith({
      firstName: 'Olivia',
      lastName: 'Bennett',
      dateOfBirth: '1990-04-12',
      gender: 'FEMALE',
      email: null,
      phone: '07700 900001',
      addressLine: null,
      city: 'London',
      postcode: 'E1 6AN',
      emergencyContactName: null,
      emergencyContactPhone: null,
    });
    expect(notifications.success).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/patients', 42]);
  });
});
