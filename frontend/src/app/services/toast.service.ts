import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';

export type NotificationType = 'success' | 'error' | 'warning' | 'info';

export interface Notification {
  uid: number;
  text: string;
  kind: NotificationType;
  lifetime: number;
}

let notificationCounter = 0;

@Injectable({ providedIn: 'root' })
export class ToastService {

  private readonly queue: Notification[] = [];
  private readonly feed$ = new BehaviorSubject<Notification[]>([]);

  readonly notifications$: Observable<Notification[]> = this.feed$.asObservable();

  /** @deprecated Use notifications$ instead */
  get toasts$() { return this.notifications$; }

  // ─── Public API ───────────────────────────────────────────────────────────────

  success(text: string, lifetime = 4000): void {
    this.enqueue(text, 'success', lifetime);
  }

  error(text: string, lifetime = 5000): void {
    this.enqueue(text, 'error', lifetime);
  }

  warning(text: string, lifetime = 4500): void {
    this.enqueue(text, 'warning', lifetime);
  }

  info(text: string, lifetime = 4000): void {
    this.enqueue(text, 'info', lifetime);
  }

  dismiss(uid: number): void {
    const index = this.queue.findIndex(n => n.uid === uid);
    if (index !== -1) {
      this.queue.splice(index, 1);
      this.feed$.next([...this.queue]);
    }
  }

  // ─── Private ──────────────────────────────────────────────────────────────────

  private enqueue(text: string, kind: NotificationType, lifetime: number): void {
    const notification: Notification = {
      uid: notificationCounter++,
      text,
      kind,
      lifetime
    };

    this.queue.push(notification);
    this.feed$.next([...this.queue]);

    if (lifetime > 0) {
      setTimeout(() => this.dismiss(notification.uid), lifetime);
    }
  }
}
