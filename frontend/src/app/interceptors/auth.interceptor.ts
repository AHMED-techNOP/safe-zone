import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const toastService = inject(ToastService);

  const isAuthEndpoint = req.url.includes('/auth/login') || req.url.includes('/auth/register');

  let authReq = req;
  if (!isAuthEndpoint) {
    const token = authService.getToken();
    if (token) {
      authReq = req.clone({
        setHeaders: {
          Authorization: `Bearer ${token}`
        }
      });
    }
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (!isAuthEndpoint && error.status === 401) {
        toastService.error('Session expired or unauthorized. Please log in.');
        authService.signOut();
      } else if (!isAuthEndpoint && error.status === 403) {
        toastService.error(error.error?.error || 'Access denied: You do not have permission to perform this action.');
      }
      return throwError(() => error);
    })
  );
};
