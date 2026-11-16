import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Role } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';
import { HasRoleDirective } from '../directives/has-role.directive';
import { BarChart } from './bar-chart/bar-chart';
import { StatusChip } from './status-chip/status-chip';

describe('StatusChip', () => {
  it('shows a readable label and a status-specific CSS class', async () => {
    const fixture = TestBed.createComponent(StatusChip);
    fixture.componentRef.setInput('status', 'CANCELLED'); // how to set a signal input in tests
    await fixture.whenStable();
    const chip: HTMLElement = fixture.nativeElement.querySelector('.chip');
    expect(chip.textContent?.trim()).toBe('Cancelled');
    expect(chip.classList).toContain('cancelled');
  });
});

describe('BarChart', () => {
  it('scales bars relative to the largest value and exposes an accessible label', async () => {
    const fixture = TestBed.createComponent(BarChart);
    fixture.componentRef.setInput('data', [
      { label: 'Mon', value: 2 },
      { label: 'Tue', value: 4 },
    ]);
    fixture.componentRef.setInput('title', 'Appointments');
    await fixture.whenStable();

    const bars = fixture.nativeElement.querySelectorAll('.bar') as NodeListOf<HTMLElement>;
    expect(bars[0].style.height).toBe('50%');
    expect(bars[1].style.height).toBe('100%');
    expect(fixture.nativeElement.querySelector('[role="img"]').getAttribute('aria-label'))
      .toBe('Appointments: Mon 2, Tue 4');
  });
});

@Component({
  imports: [HasRoleDirective],
  template: `<button *appHasRole="['ADMIN']" id="delete">Delete</button><span id="always">x</span>`,
})
class HostComponent {}

describe('HasRoleDirective', () => {
  const roles = signal<Role[]>([]);

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        { provide: AuthService, useValue: { hasAnyRole: (...allowed: Role[]) => roles().some((r) => allowed.includes(r)) } },
      ],
    });
  });

  it('hides the element for other roles and shows it when the role appears', async () => {
    roles.set(['RECEPTIONIST']);
    const fixture = TestBed.createComponent(HostComponent);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('#delete')).toBeNull();
    expect(fixture.nativeElement.querySelector('#always')).not.toBeNull();

    roles.set(['ADMIN']); // the directive's effect() reacts to the signal change
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('#delete')).not.toBeNull();
  });
});
