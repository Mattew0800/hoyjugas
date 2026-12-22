import { Component, Inject, OnDestroy, OnInit, Renderer2 } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../services/AuthService/auth-service';
import { ErrorHandlerService } from '../../services/ErrorHandlerService/error-handler.service';
import { CustomValidators } from '../../validators/custom-validators';

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './reset-password.component.html',
  styleUrl: './reset-password.component.scss'
})
export class ResetPasswordComponent implements OnInit, OnDestroy {
  form: FormGroup<{
    newPassword: FormControl<string>;
    confirmPassword: FormControl<string>;
  }>;

  token = '';
  isSubmitting = false;
  passwordReset = false;
  showPassword = false;
  showConfirmPassword = false;
  errorMessage = '';

  constructor(
    @Inject(DOCUMENT) private document: Document,
    private renderer: Renderer2,
    private route: ActivatedRoute,
    private router: Router,
    private authService: AuthService,
    private errorHandler: ErrorHandlerService
  ) {
    this.form = new FormGroup(
      {
        newPassword: new FormControl('', {
          nonNullable: true,
          validators: [
            Validators.required,
            Validators.minLength(CustomValidators.PASSWORD_MIN),
            CustomValidators.strongPasswordValidator(),
            Validators.maxLength(CustomValidators.PASSWORD_MAX)
          ]
        }),
        confirmPassword: new FormControl('', {
          nonNullable: true,
          validators: [Validators.required]
        })
      },
      { validators: this.passwordsMatchValidator }
    );
  }

  get newPasswordControl(): FormControl<string> {
    return this.form.controls.newPassword;
  }

  get confirmPasswordControl(): FormControl<string> {
    return this.form.controls.confirmPassword;
  }

  ngOnInit(): void {
    this.renderer.setStyle(this.document.body, 'background-color', '#1c1c1c');
    this.token = this.route.snapshot.queryParamMap.get('token')?.trim() ?? '';

    if (!this.token) {
      this.errorMessage = 'El enlace de recuperación no contiene un token válido.';
    }
  }

  ngOnDestroy(): void {
    this.renderer.removeStyle(this.document.body, 'background-color');
  }

  togglePasswordVisibility(): void {
    this.showPassword = !this.showPassword;
  }

  toggleConfirmPasswordVisibility(): void {
    this.showConfirmPassword = !this.showConfirmPassword;
  }

  submit(): void {
    this.errorMessage = '';

    if (!this.token) {
      this.errorMessage = 'El enlace de recuperación no contiene un token válido.';
      return;
    }

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    if (this.isSubmitting) {
      return;
    }

    this.isSubmitting = true;
    this.authService.resetPassword(this.token, this.newPasswordControl.value).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.passwordReset = true;
      },
      error: (error) => {
        this.isSubmitting = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  goToLogin(): void {
    this.router.navigate(['/sign-in']);
  }

  goToForgotPassword(): void {
    this.router.navigate(['/forgot-password']);
  }

  private readonly passwordsMatchValidator: ValidatorFn = (
    control: AbstractControl
  ): ValidationErrors | null => {
    const newPassword = control.get('newPassword')?.value;
    const confirmPassword = control.get('confirmPassword')?.value;

    if (!confirmPassword) {
      return null;
    }

    return newPassword === confirmPassword
      ? null
      : { passwordsMismatch: true };
  };
}
