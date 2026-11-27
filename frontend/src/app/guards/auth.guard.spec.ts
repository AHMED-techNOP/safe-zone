import { TestBed } from '@angular/core/testing';
import { Router, ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree } from '@angular/router';
import { authGuard, sellerGuard, guestGuard } from './auth.guard';
import { AuthService } from '../services/auth.service';

describe('Auth Guards', () => {
  let authServiceSpy: jasmine.SpyObj<AuthService>;
  let router: Router;
  const mockRoute = {} as ActivatedRouteSnapshot;
  const mockState = { url: '/dashboard' } as RouterStateSnapshot;

  beforeEach(() => {
    authServiceSpy = jasmine.createSpyObj('AuthService', [
      'isAuthenticated',
      'isSeller',
      'signOut'
    ]);

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: authServiceSpy },
        {
          provide: Router,
          useValue: {
            createUrlTree: jasmine.createSpy('createUrlTree').and.callFake((commands: any[]) => ({
              toString: () => commands.join('/')
            }))
          }
        }
      ]
    });

    router = TestBed.inject(Router);
  });

  describe('authGuard', () => {
    it('should allow access when user is authenticated', () => {
      authServiceSpy.isAuthenticated.and.returnValue(true);

      const result = TestBed.runInInjectionContext(() => authGuard(mockRoute, mockState));
      expect(result).toBeTrue();
    });

    it('should redirect to /login when user is unauthenticated', () => {
      authServiceSpy.isAuthenticated.and.returnValue(false);

      const result = TestBed.runInInjectionContext(() => authGuard(mockRoute, mockState)) as UrlTree;
      expect(authServiceSpy.signOut).toHaveBeenCalled();
      expect(router.createUrlTree).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/dashboard' } });
    });
  });

  describe('sellerGuard', () => {
    it('should allow access when user is authenticated seller', () => {
      authServiceSpy.isAuthenticated.and.returnValue(true);
      authServiceSpy.isSeller.and.returnValue(true);

      const result = TestBed.runInInjectionContext(() => sellerGuard(mockRoute, mockState));
      expect(result).toBeTrue();
    });

    it('should redirect non-seller authenticated users to /products', () => {
      authServiceSpy.isAuthenticated.and.returnValue(true);
      authServiceSpy.isSeller.and.returnValue(false);

      TestBed.runInInjectionContext(() => sellerGuard(mockRoute, mockState));
      expect(router.createUrlTree).toHaveBeenCalledWith(['/products']);
    });

    it('should redirect unauthenticated users to /login', () => {
      authServiceSpy.isAuthenticated.and.returnValue(false);

      TestBed.runInInjectionContext(() => sellerGuard(mockRoute, mockState));
      expect(authServiceSpy.signOut).toHaveBeenCalled();
      expect(router.createUrlTree).toHaveBeenCalledWith(['/login']);
    });
  });

  describe('guestGuard', () => {
    it('should allow access to guests when not authenticated', () => {
      authServiceSpy.isAuthenticated.and.returnValue(false);

      const result = TestBed.runInInjectionContext(() => guestGuard(mockRoute, mockState));
      expect(result).toBeTrue();
    });

    it('should redirect authenticated users to /products', () => {
      authServiceSpy.isAuthenticated.and.returnValue(true);

      TestBed.runInInjectionContext(() => guestGuard(mockRoute, mockState));
      expect(router.createUrlTree).toHaveBeenCalledWith(['/products']);
    });
  });
});

