import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Subject, takeUntil } from 'rxjs';
import { Notification, ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './toast.component.html',
  styleUrl: './toast.component.css'
})
export class ToastComponent implements OnInit, OnDestroy {
  notifications: Notification[] = [];

  private destroyed$ = new Subject<void>();

  constructor(private toastService: ToastService) {}

  ngOnInit() {
    this.toastService.notifications$
      .pipe(takeUntil(this.destroyed$))
      .subscribe(items => this.notifications = items);
  }

  ngOnDestroy() {
    this.destroyed$.next();
    this.destroyed$.complete();
  }

  dismiss(uid: number): void {
    this.toastService.dismiss(uid);
  }

  trackByUid(_index: number, item: Notification): number {
    return item.uid;
  }
}
