import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authServiceSpy: jasmine.SpyObj<AuthService>;
  let toastServiceSpy: jasmine.SpyObj<ToastService>;

  beforeEach(() => {
    authServiceSpy = jasmine.createSpyObj('AuthService', ['getToken', 'signOut']);
    toastServiceSpy = jasmine.createSpyObj('ToastService', ['error', 'success']);

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: authServiceSpy },
        { provide: ToastService, useValue: toastServiceSpy }
      ]
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should attach Authorization header when token is available', () => {
    authServiceSpy.getToken.and.returnValue('my-jwt-token');

    http.get('/api/products').subscribe();

    const req = httpMock.expectOne('/api/products');
    expect(req.request.headers.get('Authorization')).toBe('Bearer my-jwt-token');
    req.flush([]);
  });

  it('should NOT attach Authorization header for auth login endpoint', () => {
    authServiceSpy.getToken.and.returnValue('my-jwt-token');

    http.post('/api/auth/login', {}).subscribe();

    const req = httpMock.expectOne('/api/auth/login');
    expect(req.request.headers.has('Authorization')).toBeFalse();
    req.flush({});
  });

  it('should call signOut and show toast on 401 error', () => {
    authServiceSpy.getToken.and.returnValue('expired-token');

    http.get('/api/products').subscribe({
      error: () => {}
    });

    const req = httpMock.expectOne('/api/products');
    req.flush('Unauthorized', { status: 401, statusText: 'Unauthorized' });

    expect(toastServiceSpy.error).toHaveBeenCalledWith('Session expired or unauthorized. Please log in.');
    expect(authServiceSpy.signOut).toHaveBeenCalled();
  });

  it('should show toast on 403 forbidden error', () => {
    authServiceSpy.getToken.and.returnValue('client-token');

    http.post('/api/products', {}).subscribe({
      error: () => {}
    });

    const req = httpMock.expectOne('/api/products');
    req.flush({ error: 'Access denied' }, { status: 403, statusText: 'Forbidden' });

    expect(toastServiceSpy.error).toHaveBeenCalledWith('Access denied');
  });
});

