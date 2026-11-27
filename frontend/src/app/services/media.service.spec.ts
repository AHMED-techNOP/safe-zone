import { TestBed } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { MediaService } from './media.service';
import { environment } from '../../environments/environment';

describe('MediaService', () => {
  let service: MediaService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/media`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [MediaService]
    });

    service = TestBed.inject(MediaService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('validateFile() should accept valid JPEG under 2MB', () => {
    const file = new File(['dummy content'], 'photo.jpg', { type: 'image/jpeg' });
    const result = service.validateFile(file);
    expect(result.valid).toBeTrue();
  });

  it('validateFile() should reject non-image file', () => {
    const file = new File(['dummy content'], 'document.pdf', { type: 'application/pdf' });
    const result = service.validateFile(file);
    expect(result.valid).toBeFalse();
    expect(result.error).toContain('Only image files are allowed');
  });

  it('validateFile() should reject file exceeding 2MB', () => {
    // 3MB buffer
    const largeContent = new Uint8Array(3 * 1024 * 1024);
    const file = new File([largeContent], 'large.png', { type: 'image/png' });
    const result = service.validateFile(file);
    expect(result.valid).toBeFalse();
    expect(result.error).toContain('exceeds the 2 MB limit');
  });

  it('resolveUrl() should return correct image URL', () => {
    const url = service.resolveUrl('img123');
    expect(url).toBe(`${baseUrl}/images/img123`);
  });

  it('upload() should post FormData with file', () => {
    const file = new File(['content'], 'test.png', { type: 'image/png' });

    service.upload(file, 'prod1').subscribe();

    const req = httpMock.expectOne(`${baseUrl}/images`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body instanceof FormData).toBeTrue();
    req.flush({ id: 'img123', filename: 'test.png' });
  });

  it('delete() should send DELETE request', () => {
    service.delete('img123').subscribe();

    const req = httpMock.expectOne(`${baseUrl}/images/img123`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});

