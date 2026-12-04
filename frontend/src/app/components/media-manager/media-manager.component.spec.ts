import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { MediaManagerComponent } from './media-manager.component';
import { MediaService } from '../../services/media.service';
import { AuthService } from '../../services/auth.service';
import { ToastService } from '../../services/toast.service';
import { MediaItem } from '../../models/models';

describe('MediaManagerComponent', () => {
  let component: MediaManagerComponent;
  let fixture: ComponentFixture<MediaManagerComponent>;
  let mediaServiceSpy: jasmine.SpyObj<MediaService>;
  let authServiceSpy: jasmine.SpyObj<AuthService>;
  let toastServiceSpy: jasmine.SpyObj<ToastService>;

  const sampleMedia: MediaItem = {
    id: 'm1',
    filename: 'stored.png',
    originalFilename: 'photo.png',
    contentType: 'image/png',
    size: 2048,
    sellerId: 'seller-1',
    productId: 'p1',
    url: '/media/images/m1',
    createdAt: '2026-01-01T00:00:00Z'
  };

  beforeEach(async () => {
    mediaServiceSpy = jasmine.createSpyObj('MediaService', [
      'getImagesBySeller',
      'validateFile',
      'uploadImage',
      'deleteImage',
      'getImageUrl',
      'downloadImage'
    ]);
    authServiceSpy = jasmine.createSpyObj('AuthService', ['getCurrentUser']);
    toastServiceSpy = jasmine.createSpyObj('ToastService', ['success', 'error']);

    authServiceSpy.getCurrentUser.and.returnValue({
      userId: 'seller-1',
      id: 'seller-1',
      username: 'seller',
      email: 'seller@example.com',
      name: 'Seller User',
      role: 'SELLER'
    });
    mediaServiceSpy.getImagesBySeller.and.returnValue(of([sampleMedia]));
    mediaServiceSpy.getImageUrl.and.returnValue('https://localhost:8443/api/media/images/m1');

    await TestBed.configureTestingModule({
      imports: [MediaManagerComponent],
      providers: [
        { provide: MediaService, useValue: mediaServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
        { provide: ToastService, useValue: toastServiceSpy }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(MediaManagerComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads seller media on init', () => {
    expect(component.mediaItems.length).toBe(1);
    expect(component.isLoading).toBeFalse();
  });

  it('rejects invalid files during uploadFiles()', () => {
    const dt = new DataTransfer();
    dt.items.add(new File(['bad'], 'doc.pdf', { type: 'application/pdf' }));
    mediaServiceSpy.validateFile.and.returnValue({ valid: false, error: 'Only image files allowed' });

    component.uploadFiles(dt.files);

    expect(component.uploadError).toBe('Only image files allowed');
    expect(toastServiceSpy.error).toHaveBeenCalledWith('Only image files allowed');
    expect(mediaServiceSpy.uploadImage).not.toHaveBeenCalled();
  });

  it('uploads valid files and refreshes media list', () => {
    const dt = new DataTransfer();
    dt.items.add(new File(['img'], 'pic.png', { type: 'image/png' }));
    mediaServiceSpy.validateFile.and.returnValue({ valid: true });
    mediaServiceSpy.uploadImage.and.returnValue(of(sampleMedia));

    component.uploadFiles(dt.files);

    expect(mediaServiceSpy.uploadImage).toHaveBeenCalledTimes(1);
    expect(toastServiceSpy.success).toHaveBeenCalled();
    expect(component.isUploading).toBeFalse();
  });

  it('handles upload error cleanly', () => {
    const dt = new DataTransfer();
    dt.items.add(new File(['img'], 'pic.png', { type: 'image/png' }));
    mediaServiceSpy.validateFile.and.returnValue({ valid: true });
    mediaServiceSpy.uploadImage.and.returnValue(throwError(() => ({ error: { error: 'Upload failed' } })));

    component.uploadFiles(dt.files);

    expect(toastServiceSpy.error).toHaveBeenCalledWith('Upload failed');
    expect(component.isUploading).toBeFalse();
  });

  it('deletes image and formats sizes', () => {
    mediaServiceSpy.deleteImage.and.returnValue(of(void 0));
    component.deleteImage('m1');

    expect(component.mediaItems.length).toBe(0);
    expect(toastServiceSpy.success).toHaveBeenCalledWith('Image deleted successfully');
    expect(component.formatSize(500)).toBe('500 B');
    expect(component.formatSize(2048)).toBe('2.0 KB');
    expect(component.formatSize(2 * 1024 * 1024)).toBe('2.0 MB');
  });
});

