import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { MediaItem } from '../models/models';
import { environment } from '../../environments/environment';

const MEDIA_BASE = `${environment.apiUrl}/media`;

const MAX_FILE_SIZE_MB = 2;
const ACCEPTED_MIME_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/bmp', 'image/svg+xml'];

@Injectable({ providedIn: 'root' })
export class MediaService {

  constructor(private http: HttpClient) {}

  // ─── Upload ───────────────────────────────────────────────────────────────────

  upload(file: File, productId?: string): Observable<MediaItem> {
    const form = new FormData();
    form.append('file', file);
    if (productId) form.append('productId', productId);
    return this.http.post<MediaItem>(`${MEDIA_BASE}/images`, form);
  }

  // ─── Fetch ────────────────────────────────────────────────────────────────────

  resolveUrl(mediaId: string): string {
    return `${MEDIA_BASE}/images/${mediaId}`;
  }

  byProduct(productId: string): Observable<MediaItem[]> {
    return this.http.get<MediaItem[]>(`${MEDIA_BASE}/images/product/${productId}`);
  }

  bySeller(sellerId: string): Observable<MediaItem[]> {
    return this.http.get<MediaItem[]>(`${MEDIA_BASE}/images/seller/${sellerId}`);
  }

  // ─── Delete ───────────────────────────────────────────────────────────────────

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${MEDIA_BASE}/images/${id}`);
  }

  // ─── Download ────────────────────────────────────────────────────────────────

  triggerDownload(id: string, filename = 'image.jpg'): void {
    const url = this.resolveUrl(id);
    this.http.get(url, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const objectUrl = window.URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = objectUrl;
        anchor.download = filename;
        document.body.appendChild(anchor);
        anchor.click();
        document.body.removeChild(anchor);
        window.URL.revokeObjectURL(objectUrl);
      },
      error: () => window.open(url, '_blank')
    });
  }

  // ─── Validation ───────────────────────────────────────────────────────────────

  validateFile(file: File): { valid: boolean; error?: string } {
    const maxBytes = MAX_FILE_SIZE_MB * 1024 * 1024;

    if (!ACCEPTED_MIME_TYPES.includes(file.type)) {
      return { valid: false, error: 'Only image files are allowed (JPEG, PNG, GIF, WebP, BMP, SVG)' };
    }

    if (file.size > maxBytes) {
      return { valid: false, error: `File size exceeds the ${MAX_FILE_SIZE_MB} MB limit` };
    }

    return { valid: true };
  }

  // ─── Legacy Aliases ───────────────────────────────────────────────────────────

  uploadImage(file: File, productId?: string): Observable<MediaItem> { return this.upload(file, productId); }
  getImageUrl(id: string): string                                    { return this.resolveUrl(id); }
  getImagesByProduct(pid: string): Observable<MediaItem[]>           { return this.byProduct(pid); }
  getImagesBySeller(sid: string): Observable<MediaItem[]>            { return this.bySeller(sid); }
  deleteImage(id: string): Observable<void>                          { return this.delete(id); }
  downloadImage(id: string, name = 'image.jpg'): void               { this.triggerDownload(id, name); }
}
