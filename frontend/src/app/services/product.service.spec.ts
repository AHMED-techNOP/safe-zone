import { TestBed } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { ProductService } from './product.service';
import { Product, ProductRequest } from '../models/models';
import { environment } from '../../environments/environment';

describe('ProductService', () => {
  let service: ProductService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/products`;

  const mockProduct: Product = {
    id: 'p1',
    name: 'Sample Product',
    description: 'Description',
    price: 49.99,
    quantity: 10,
    sellerId: 's1',
    imageUrls: ['img1'],
    createdAt: '2026-01-01',
    updatedAt: '2026-01-01'
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [ProductService]
    });

    service = TestBed.inject(ProductService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('fetchAll() should return product list', () => {
    service.fetchAll().subscribe(products => {
      expect(products.length).toBe(1);
      expect(products[0].name).toBe('Sample Product');
    });

    const req = httpMock.expectOne(baseUrl);
    expect(req.request.method).toBe('GET');
    req.flush([mockProduct]);
  });

  it('fetchById() should return single product', () => {
    service.fetchById('p1').subscribe(product => {
      expect(product.id).toBe('p1');
      expect(product.price).toBe(49.99);
    });

    const req = httpMock.expectOne(`${baseUrl}/p1`);
    expect(req.request.method).toBe('GET');
    req.flush(mockProduct);
  });

  it('create() should send POST request', () => {
    const payload: ProductRequest = {
      name: 'New Item',
      description: 'Desc',
      price: 29.99,
      quantity: 5
    };

    service.create(payload).subscribe(product => {
      expect(product.name).toBe('Sample Product');
    });

    const req = httpMock.expectOne(baseUrl);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush(mockProduct);
  });

  it('remove() should send DELETE request', () => {
    service.remove('p1').subscribe();

    const req = httpMock.expectOne(`${baseUrl}/p1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('fetchBySeller() should query seller endpoint', () => {
    service.fetchBySeller('s1').subscribe(products => {
      expect(products.length).toBe(1);
    });

    const req = httpMock.expectOne(`${baseUrl}/seller/s1`);
    expect(req.request.method).toBe('GET');
    req.flush([mockProduct]);
  });
});

