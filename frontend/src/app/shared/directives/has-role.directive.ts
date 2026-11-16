import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';
import { Role } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';

/**
 * Structural directive: renders its element only for the given roles.
 *
 *   <button *appHasRole="['ADMIN']">Delete</button>
 *
 * This only hides UI – the API still enforces permissions (a hidden button is not security).
 */
@Directive({ selector: '[appHasRole]' })
export class HasRoleDirective {
  private readonly templateRef = inject(TemplateRef<unknown>);
  private readonly viewContainer = inject(ViewContainerRef);
  private readonly authService = inject(AuthService);

  readonly appHasRole = input.required<Role[]>();
  private rendered = false;

  constructor() {
    // effect() re-runs whenever a signal it reads changes (the roles input or the logged-in user).
    effect(() => {
      const allowed = this.authService.hasAnyRole(...this.appHasRole());
      if (allowed && !this.rendered) {
        this.viewContainer.createEmbeddedView(this.templateRef);
        this.rendered = true;
      } else if (!allowed && this.rendered) {
        this.viewContainer.clear();
        this.rendered = false;
      }
    });
  }
}
