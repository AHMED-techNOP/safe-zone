import { TestBed } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let routerSpy: jasmine.SpyObj<Router>;

  // Valid JWT token with { sub: "u123", username: "testuser", role: "SELLER", exp: 4102444800 } (year 2100)
  const validToken = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1MTIzIiwidXNlcm5hbWUiOiJ0ZXN0dXNlciIsInJvbGUiOiJTRUxMRVIiLCJleHAiOjQxMDI0NDQ4MDB9.somerandomsignature';

  // Expired token (exp in past)
  const expiredToken = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1MTIzIiwidXNlcm5hbWUiOiJ0ZXN0dXNlciIsInJvbGUiOiJTRUxMRVIiLCJleHAiOjEwMDAwMDAwMDB9.somerandomsignature';

  beforeEach(() => {
    localStorage.clear();
    routerSpy = jasmine.createSpyObj('Router', ['navigate']);

    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [
        AuthService,
        { provide: Router, useValue: routerSpy }
      ]
    });

    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    localStorage.clear();
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should return false for isAuthenticated() when no token exists', () => {
    expect(service.isAuthenticated()).toBeFalse();
  });

  it('should return true for isAuthenticated() when valid token is stored', () => {
    localStorage.setItem('auth_token', validToken);
    expect(service.isAuthenticated()).toBeTrue();
  });

  it('should reject expired tokens', () => {
    localStorage.setItem('auth_token', expiredToken);
    expect(service.isAuthenticated()).toBeFalse();
  });

  it('should get token directly from localStorage', () => {
    localStorage.setItem('auth_token', validToken);
    expect(service.getToken()).toBe(validToken);
  });

  it('should clear token and navigate to login on signOut()', () => {
    localStorage.setItem('auth_token', validToken);
    service.signOut();

    expect(localStorage.getItem('auth_token')).toBeNull();
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('should correctly identify SELLER role', () => {
    localStorage.setItem('auth_token', validToken);
    expect(service.isSeller()).toBeTrue();
    expect(service.isClient()).toBeFalse();
  });

  it('should send POST request on signIn() and store token', () => {
    const loginPayload = { username: 'testuser', password: 'password123' };

    service.signIn(loginPayload).subscribe();

    const loginReq = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(loginReq.request.method).toBe('POST');
    loginReq.flush({ token: validToken });

    // Should fetch profile after storing token
    const profileReq = httpMock.expectOne(`${environment.apiUrl}/me`);
    profileReq.flush({
      id: 'u123',
      username: 'testuser',
      email: 'test@example.com',
      name: 'Test User',
      role: 'SELLER'
    });

    expect(localStorage.getItem('auth_token')).toBe(validToken);
  });
});

