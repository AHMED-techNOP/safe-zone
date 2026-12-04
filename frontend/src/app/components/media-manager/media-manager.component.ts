import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MediaService } from '../../services/media.service';
import { AuthService } from '../../services/auth.service';
import { ToastService } from '../../services/toast.service';
import { MediaItem } from '../../models/models';

@Component({
  selector: 'app-media-manager',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './media-manager.component.html',
  styleUrl: './media-manager.component.css'
})
export class MediaManagerComponent implements OnInit {
  mediaItems: MediaItem[] = [];
  isLoading = true;
  isUploading = false;
  isDragOver = false;
  uploadError = '';
  uploadSuccess = '';
  uploadProgress = 0;

  constructor(
    private mediaService: MediaService,
    private authService: AuthService,
    private toastService: ToastService
  ) {}

  ngOnInit() {
    this.loadMedia();
  }

  loadMedia() {
    const user = this.authService.getCurrentUser();
    if (!user) return;

    this.isLoading = true;
    this.mediaService.getImagesBySeller(user.userId).subscribe({
      next: (items) => {
        this.mediaItems = items;
        this.isLoading = false;
      },
      error: () => {
        this.isLoading = false;
      }
    });
  }

  onFileSelect(event: any) {
    const files: FileList = event.target.files;
    this.uploadFiles(files);
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = true;
  }

  onDragLeave(event: DragEvent) {
    event.preventDefault();
    this.isDragOver = false;
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = false;
    if (event.dataTransfer?.files) {
      this.uploadFiles(event.dataTransfer.files);
    }
  }

  uploadFiles(files: FileList) {
    this.uploadError = '';
    this.uploadSuccess = '';

    const fileList = Array.from(files);
    for (const file of fileList) {
      const validation = this.mediaService.validateFile(file);
      if (!validation.valid) {
        this.uploadError = validation.error || 'Invalid file';
        this.toastService.error(this.uploadError);
        return;
      }
    }

    this.isUploading = true;
    this.uploadProgress = 0;
    let completed = 0;
    const total = fileList.length;

    for (const file of fileList) {
      this.mediaService.uploadImage(file).subscribe({
        next: () => {
          completed++;
          this.uploadProgress = Math.round((completed / total) * 100);
          if (completed === total) {
            this.isUploading = false;
            this.uploadSuccess = `${total} image(s) uploaded successfully!`;
            this.toastService.success(this.uploadSuccess);
            this.loadMedia();
            setTimeout(() => this.uploadSuccess = '', 3000);
          }
        },
        error: (err) => {
          completed++;
          this.uploadProgress = Math.round((completed / total) * 100);
          this.uploadError = err.error?.error || 'Failed to upload image';
          this.toastService.error(this.uploadError);
          if (completed === total) {
            this.isUploading = false;
            this.loadMedia();
          }
        }
      });
    }
  }

  deleteImage(id: string) {
    this.mediaService.deleteImage(id).subscribe({
      next: () => {
        this.mediaItems = this.mediaItems.filter(item => item.id !== id);
        this.toastService.success('Image deleted successfully');
      },
      error: (err) => {
        this.uploadError = err.error?.error || 'Failed to delete image';
        this.toastService.error(this.uploadError);
      }
    });
  }

  getImageUrl(id: string): string {
    return this.mediaService.getImageUrl(id);
  }

  downloadImage(id: string, filename: string) {
    this.mediaService.downloadImage(id, filename);
  }

  formatSize(bytes: number): string {
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
  }

  onImageError(event: any) {
    event.target.src = '';
  }
}
