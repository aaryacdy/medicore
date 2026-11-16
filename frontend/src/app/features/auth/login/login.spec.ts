import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../services/auth.service';
import { user } from '../../../testing/test-data';
import { Login } from './login';

/** Component test: render the real template, interact with it like a user would. */
describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let component: Login;
  let element: HTMLElement;
  const authService = { login: vi.fn(), homeRoute: vi.fn(() => '/dashboard') };

  beforeEach(async () => {
    authService.login.mockReset();
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), { provide: AuthService, useValue: authService }],
    }).compileComponents();

    fixture = TestBed.createComponent(Login);
    component = fixture.componentInstance;
    element = fixture.nativeElement;
    await fixture.whenStable();
  });

  function type(selector: string, value: string): void {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  function submit(): void {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('starts with an invalid, empty form', () => {
    expect(component.form.valid).toBe(false);
    expect(component.form.controls.email.hasError('required')).toBe(true);
  });

  it('rejects a malformed email', () => {
    type('input[formControlName="email"]', 'not-an-email');
    expect(component.form.controls.email.hasError('email')).toBe(true);
  });

  it('does not call the API when the form is invalid, and shows field errors', async () => {
    submit();
    await fixture.whenStable();

    expect(authService.login).not.toHaveBeenCalled();
    expect(element.textContent).toContain('Email is required');
  });

  it('logs in and navigates to the home route', async () => {
    authService.login.mockReturnValue(of(user(['ADMIN'])));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    type('input[formControlName="email"]', 'admin@medicore.example');
    type('input[formControlName="password"]', 'MediCore@2026');
    submit();
    await fixture.whenStable();

    expect(authService.login).toHaveBeenCalledWith({ email: 'admin@medicore.example', password: 'MediCore@2026' });
    expect(navigate).toHaveBeenCalledWith('/dashboard');
  });

  it('shows the server message when the credentials are wrong', async () => {
    authService.login.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401, error: { message: 'Invalid email or password' } })),
    );

    type('input[formControlName="email"]', 'admin@medicore.example');
    type('input[formControlName="password"]', 'wrong');
    submit();
    await fixture.whenStable();

    expect(element.querySelector('[data-testid="login-error"]')?.textContent).toContain('Invalid email or password');
    expect(component.submitting()).toBe(false);
  });
});
