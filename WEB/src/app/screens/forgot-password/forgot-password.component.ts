import { Component, Inject, OnDestroy, OnInit, Renderer2 } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../services/AuthService/auth-service';
import { ErrorHandlerService } from '../../services/ErrorHandlerService/error-handler.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './forgot-password.component.html',
  styleUrl: './forgot-password.component.scss'
})
export class ForgotPasswordComponent implements OnInit, OnDestroy {
  form: FormGroup<{
    email: FormControl<string>;
  }>;

  isSubmitting = false;
  emailSent = false;
  submittedEmail = '';
  errorMessage = '';
  resendCooldown = 0;

  private cooldownInterval?: ReturnType<typeof setInterval>;

  constructor(
    @Inject(DOCUMENT) private document: Document,
    private renderer: Renderer2,
    private router: Router,
    private authService: AuthService,
    private errorHandler: ErrorHandlerService
  ) {
    this.form = new FormGroup({
      email: new FormControl('', {
        nonNullable: true,
        validators: [
          Validators.required,
          Validators.pattern(
            /^(?!.*\.{2})[a-zA-Z0-9](?:[a-zA-Z0-9._%+-]*[a-zA-Z0-9])?@[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?)*\.[a-zA-Z]{2,}$/
          ),
          Validators.maxLength(254)
        ]
      })
    });
  }

  get emailControl(): FormControl<string> {
    return this.form.controls.email;
  }

  ngOnInit(): void {
    this.renderer.setStyle(this.document.body, 'background-color', '#1c1c1c');

    const passedEmail = history.state?.['email'];
    if (typeof passedEmail === 'string' && passedEmail.trim()) {
      this.emailControl.setValue(passedEmail.trim());
    }
  }

  ngOnDestroy(): void {
    this.renderer.removeStyle(this.document.body, 'background-color');
    this.clearCooldown();
  }

  submit(): void {
    this.errorMessage = '';
    const trimmedEmail = this.emailControl.value.trim();
    this.emailControl.setValue(trimmedEmail);

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    if (this.isSubmitting) {
      return;
    }

    this.sendResetRequest(trimmedEmail, true);
  }

  resend(): void {
    if (this.isSubmitting || this.resendCooldown > 0 || !this.submittedEmail) {
      return;
    }

    this.errorMessage = '';
    this.sendResetRequest(this.submittedEmail, false);
  }

  useAnotherEmail(): void {
    this.emailSent = false;
    this.errorMessage = '';
  }

  goToLogin(): void {
    this.router.navigate(['/sign-in']);
  }

  private sendResetRequest(email: string, isInitialSubmit: boolean): void {
    this.isSubmitting = true;

    this.authService.forgotPassword(email).subscribe({
      next: () => {
        this.isSubmitting = false;
        if (isInitialSubmit) {
          this.submittedEmail = email;
          this.emailSent = true;
        }
        this.startResendCooldown();
      },
      error: (err) => {
        this.isSubmitting = false;
        this.errorMessage = this.errorHandler.getMessage(err);
      }
    });
  }

  private startResendCooldown(): void {
    this.clearCooldown();
    this.resendCooldown = 30;
    this.cooldownInterval = setInterval(() => {
      this.resendCooldown -= 1;
      if (this.resendCooldown <= 0) {
        this.clearCooldown();
      }
    }, 1000);
  }

  private clearCooldown(): void {
    if (this.cooldownInterval) {
      clearInterval(this.cooldownInterval);
      this.cooldownInterval = undefined;
    }
    this.resendCooldown = 0;
  }
}
