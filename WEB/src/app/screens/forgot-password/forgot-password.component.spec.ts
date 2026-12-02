import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ForgotPasswordComponent } from './forgot-password.component';
import { AuthService } from '../../services/AuthService/auth-service';

describe('ForgotPasswordComponent', () => {
  let component: ForgotPasswordComponent;
  let fixture: ComponentFixture<ForgotPasswordComponent>;
  let authServiceSpy: jasmine.SpyObj<AuthService>;

  beforeEach(async () => {
    authServiceSpy = jasmine.createSpyObj('AuthService', ['forgotPassword']);

    await TestBed.configureTestingModule({
      imports: [ForgotPasswordComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceSpy }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(ForgotPasswordComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should not submit when email is invalid', () => {
    component.emailControl.setValue('invalid-email');
    component.submit();

    expect(component.form.invalid).toBeTrue();
    expect(authServiceSpy.forgotPassword).not.toHaveBeenCalled();
  });

  it('should call forgotPassword and show confirmation state on valid submit', () => {
    authServiceSpy.forgotPassword.and.returnValue(of('Si el email existe, se envió un link de recuperación.'));

    component.emailControl.setValue('test@example.com');
    component.submit();

    expect(authServiceSpy.forgotPassword).toHaveBeenCalledWith('test@example.com');
    expect(component.emailSent).toBeTrue();
    expect(component.submittedEmail).toBe('test@example.com');
  });

  it('should show error message if forgotPassword fails', () => {
    authServiceSpy.forgotPassword.and.returnValue(
      throwError(() => new Error('Error de servidor'))
    );

    component.emailControl.setValue('test@example.com');
    component.submit();

    expect(component.emailSent).toBeFalse();
    expect(component.errorMessage).toBe('Error de servidor');
  });
});
