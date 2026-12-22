
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { ErrorHandlerService } from '../services/ErrorHandlerService/error-handler.service';

export const httpErrorInterceptor: HttpInterceptorFn = (req, next) => {
  const errorHandler = inject(ErrorHandlerService);
  const router = inject(Router);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      console.error(
        `[HTTP ${error.status}] ${req.method} ${req.url}`,
        error.error
      );

      const isStockMovementRequest =
        req.url.includes('/product/register-movement');

      const responseMessage =
        typeof error.error === 'string'
          ? error.error
          : error.error?.message;

      const isInvalidEmployeePin =
        error.status === 401 &&
        isStockMovementRequest &&
        responseMessage === 'PIN incorrecto';

      if (
        error.status === 401 &&
        !req.url.endsWith('/login') &&
        !isInvalidEmployeePin
      ) {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        sessionStorage.clear();
        router.navigate(['/sign-in']);
      }

      if (error.status === 403) {
        console.error('Backend: Acceso denegado');
      }

      if (error.status === 0) {
        console.error('Error de conexión con el servidor');
      }

      if (error.status >= 500) {
        console.error(`Error interno del servidor: ${error.status}`);
      }

      errorHandler.getMessage(error);

      return throwError(() => error);
    })
  );
};
