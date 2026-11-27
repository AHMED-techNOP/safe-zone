import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Subject, takeUntil } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { MediaService } from '../../services/media.service';
import { ToastService } from '../../services/toast.service';
import { User } from '../../models/models';
import { environment } from '../../../environments/environment';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css'
})
export class ProfileComponent implements OnInit, OnDestroy {
  profileForm: FormGroup;
  user: User | null = null;

  isEditing = false;
  isLoading = false;
  isUploadingAvatar = false;
  showConfirmModal = false;
  isSeller = false;
  avatarImageUrl: string | null = null;

  private destroy$ = new Subject<void>();

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private mediaService: MediaService,
    private toastService: ToastService,
    private router: Router
  ) {
    this.profileForm = this.fb.group({
      name:     [''],
      username: ['', Validators.minLength(3)],
      email:    ['', Validators.email]
    });
  }

  ngOnInit() {
    this.authService.currentUser$
      .pipe(takeUntil(this.destroy$))
      .subscribe(currentUser => {
        if (!currentUser) {
          this.user = null;
          this.profileForm.reset();
          this.router.navigate(['/login']);
        } else {
          this.isSeller = currentUser.role === 'SELLER';
          this.updateAvatarUrl(currentUser.avatarUrl);
          this.loadProfile();
        }
      });
  }

  ngOnDestroy() {
    this.destroy$.next();
    this.destroy$.complete();
  }

  // ─── View / Edit Toggle ───────────────────────────────────────────────────────

  enableEditing() {
    // Pre-fill form with current values
    this.profileForm.patchValue({
      name:     this.user?.name     ?? '',
      username: this.user?.username ?? '',
      email:    this.user?.email    ?? ''
    });
    this.profileForm.markAsUntouched();
    this.isEditing = true;
  }

  cancelEditing() {
    this.isEditing = false;
    this.showConfirmModal = false;
    this.profileForm.reset();
  }

  // ─── Confirmation Modal ───────────────────────────────────────────────────────

  requestConfirm() {
    if (this.profileForm.invalid) return;
    this.showConfirmModal = true;
  }

  // ─── Save ────────────────────────────────────────────────────────────────────

  onSubmit() {
    if (this.profileForm.invalid) return;

    this.isLoading = true;

    this.authService.updateProfile(this.profileForm.value).subscribe({
      next: (user) => {
        this.user = user;
        this.isLoading = false;
        this.isEditing = false;
        this.showConfirmModal = false;
        this.toastService.success('Profile updated successfully!');
      },
      error: (err) => {
        this.isLoading = false;
        this.showConfirmModal = false;
        this.toastService.error(err.error?.error || 'Failed to update profile');
      }
    });
  }

  // ─── Avatar ───────────────────────────────────────────────────────────────────

  loadProfile() {
    this.authService.getProfile().subscribe({
      next: (user) => {
        this.user = user;
        this.updateAvatarUrl(user.avatarUrl);
      },
      error: (err) => {
        this.toastService.error(err.error?.error || 'Failed to load profile');
      }
    });
  }

  onAvatarSelect(event: any) {
    const file = event.target.files?.[0];
    if (!file) return;

    const validation = this.mediaService.validateFile(file);
    if (!validation.valid) {
      this.toastService.error(validation.error || 'Invalid file');
      return;
    }

    this.isUploadingAvatar = true;
    this.authService.uploadAvatar(file).subscribe({
      next: (user) => {
        this.user = user;
        this.updateAvatarUrl(user.avatarUrl);
        this.isUploadingAvatar = false;
        this.toastService.success('Avatar updated successfully!');
      },
      error: (err) => {
        this.isUploadingAvatar = false;
        this.toastService.error(err.error?.error || 'Failed to upload avatar');
      }
    });
  }

  onAvatarError() {
    this.avatarImageUrl = null;
  }

  private updateAvatarUrl(avatarId?: string) {
    this.avatarImageUrl = avatarId
      ? `${environment.apiUrl}/media/images/${avatarId}`
      : null;
  }
}
