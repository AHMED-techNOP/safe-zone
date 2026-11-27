import { Injectable, NgZone } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, of } from 'rxjs';
import { tap, switchMap, catchError, map } from 'rxjs/operators';
import { AuthResponse, LoginRequest, RegisterRequest, User, UserSession } from '../models/models';
import { environment } from '../../environments/environment';

const TOKEN_KEY = 'auth_token';
const LEGACY_SESSION_KEY = 'auth_session';

@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly baseUrl = environment.apiUrl;
  private readonly sessionState = new BehaviorSubject<UserSession | null>(null);

  readonly currentUser$ = this.sessionState.asObservable();

  constructor(
    private http: HttpClient,
    private router: Router,
    private ngZone: NgZone
  ) {
    // Automatically migrate legacy session if present
    const legacy = localStorage.getItem(LEGACY_SESSION_KEY);
    if (legacy) {
      try {
        const parsed = JSON.parse(legacy);
        if (parsed?.token && !localStorage.getItem(TOKEN_KEY)) {
          localStorage.setItem(TOKEN_KEY, parsed.token);
        }
      } catch {}
      localStorage.removeItem(LEGACY_SESSION_KEY);
    }

    // Initialize session from token if valid
    this.initSessionFromStorage();

    // Listen to storage events across tabs or DevTools
    window.addEventListener('storage', (event: StorageEvent) => {
      if (event.key === TOKEN_KEY || event.key === LEGACY_SESSION_KEY) {
        this.ngZone.run(() => {
          this.initSessionFromStorage();
        });
      }
    });
  }

  private initSessionFromStorage(): void {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token || !this.isTokenValid(token)) {
      if (this.sessionState.value) {
        this.sessionState.next(null);
      }
      return;
    }

    const session = this.buildSessionFromToken(token);
    this.sessionState.next(session);

    // Fetch up-to-date user profile into memory (does not block, only signs out on 401)
    this.fetchProfile().subscribe({
      next: (profile) => this.syncSessionProfile(profile),
      error: (err) => {
        if (err?.status === 401) {
          this.signOut();
        }
      }
    });
  }

  // ─── Auth Operations ─────────────────────────────────────────────────────────

  signUp(payload: RegisterRequest): Observable<UserSession> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/register`, payload).pipe(
      tap(res => this.storeToken(res.token)),
      switchMap(() => this.hydrateSession())
    );
  }

  signIn(payload: LoginRequest): Observable<UserSession> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/login`, payload).pipe(
      tap(res => this.storeToken(res.token)),
      switchMap(() => this.hydrateSession())
    );
  }

  signOut(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(LEGACY_SESSION_KEY);
    this.sessionState.next(null);
    this.router.navigate(['/login']);
  }

  // ─── Profile Operations ───────────────────────────────────────────────────────

  fetchProfile(): Observable<User> {
    return this.http.get<User>(`${this.baseUrl}/me`);
  }

  patchProfile(changes: Partial<User>): Observable<User> {
    return this.http.put<User>(`${this.baseUrl}/me`, changes).pipe(
      tap(updated => this.syncSessionProfile(updated))
    );
  }

  changeAvatar(imageFile: File): Observable<User> {
    const form = new FormData();
    form.append('file', imageFile);
    return this.http.post<any>(`${this.baseUrl}/media/images`, form).pipe(
      switchMap(media => this.patchProfile({ avatarUrl: media.id }))
    );
  }

  // ─── Token & Validation ───────────────────────────────────────────────────────

  validateSession(): Observable<boolean> {
    const token = this.getToken();
    if (!token) {
      return of(false);
    }

    return this.fetchProfile().pipe(
      map(user => {
        this.syncSessionProfile(user);
        return true;
      }),
      catchError((err) => {
        if (err?.status === 401) {
          this.signOut();
        }
        return of(false);
      })
    );
  }

  getToken(): string | null {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token || !this.isTokenValid(token)) {
      if (this.sessionState.value) {
        this.sessionState.next(null);
      }
      return null;
    }
    return token;
  }

  isAuthenticated(): boolean {
    const token = localStorage.getItem(TOKEN_KEY);
    return this.isTokenValid(token);
  }

  /** @deprecated Use isAuthenticated() */
  isLoggedIn(): boolean {
    return this.isAuthenticated();
  }

  hasRole(role: string): boolean {
    if (!this.isAuthenticated()) return false;
    if (this.sessionState.value?.role === role) return true;
    const token = this.getToken();
    if (token) {
      const claims = this.decodePayload(token);
      return claims?.role === role;
    }
    return false;
  }

  isSeller(): boolean {
    return this.hasRole('SELLER');
  }

  isClient(): boolean {
    return this.hasRole('CLIENT');
  }

  getCurrentUser(): UserSession | null {
    if (!this.isAuthenticated()) {
      return null;
    }
    if (!this.sessionState.value) {
      const token = this.getToken();
      if (token) {
        const session = this.buildSessionFromToken(token);
        this.sessionState.next(session);
        return session;
      }
    }
    return this.sessionState.value;
  }

  resolveAvatarUrl(): string | null {
    const session = this.sessionState.value;
    return session?.avatarUrl
      ? `${this.baseUrl}/media/images/${session.avatarUrl}`
      : null;
  }

  // ─── Private Helpers ──────────────────────────────────────────────────────────

  private storeToken(token: string): void {
    if (!token) return;
    localStorage.setItem(TOKEN_KEY, token);
    const session = this.buildSessionFromToken(token);
    this.sessionState.next(session);
  }

  private hydrateSession(): Observable<UserSession> {
    return this.fetchProfile().pipe(
      map(profile => {
        this.syncSessionProfile(profile);
        return this.sessionState.value!;
      }),
      catchError(() => {
        return of(this.sessionState.value!);
      })
    );
  }

  private isTokenValid(token?: string | null): boolean {
    if (!token || typeof token !== 'string') return false;
    const payload = this.decodePayload(token);
    if (!payload || typeof payload !== 'object') return false;

    // Check expiration
    if (payload.exp && typeof payload.exp === 'number') {
      const isExpired = Date.now() >= payload.exp * 1000;
      if (isExpired) return false;
    }

    return true;
  }

  private decodePayload(token: string): any {
    try {
      const segments = token.split('.');
      if (segments.length !== 3) return null;
      let base64 = segments[1].replace(/-/g, '+').replace(/_/g, '/');
      const pad = base64.length % 4;
      if (pad) {
        base64 += '='.repeat(4 - pad);
      }
      return JSON.parse(window.atob(base64));
    } catch {
      return null;
    }
  }

  private buildSessionFromToken(token: string): UserSession {
    const claims = this.decodePayload(token) || {};
    const userId = claims.sub || '';
    const username = claims.username || '';
    const role = claims.role || 'CLIENT';

    return {
      userId,
      id: userId,
      username,
      name: username,
      email: '',
      role
    };
  }

  private syncSessionProfile(updated: User): void {
    const active = this.sessionState.value;
    const userId = updated.id || active?.userId || '';
    this.sessionState.next({
      userId,
      id: userId,
      name: updated.name || active?.name || '',
      username: updated.username || active?.username || '',
      email: updated.email || active?.email || '',
      role: updated.role || active?.role || 'CLIENT',
      avatarUrl: updated.avatarUrl ?? active?.avatarUrl
    });
  }

  // ─── Legacy Aliases ───────────────────────────────────────────────────────────

  register(request: RegisterRequest): Observable<UserSession> {
    return this.signUp(request);
  }

  login(request: LoginRequest): Observable<UserSession> {
    return this.signIn(request);
  }

  logout(): void {
    this.signOut();
  }

  getProfile() {
    return this.fetchProfile();
  }

  updateProfile(data: any): Observable<User> {
    return this.patchProfile(data);
  }

  uploadAvatar(file: File): Observable<User> {
    return this.changeAvatar(file);
  }

  getAvatarUrl(): string | null {
    return this.resolveAvatarUrl();
  }
}
