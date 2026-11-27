import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Product, ProductRequest } from '../models/models';
import { environment } from '../../environments/environment';

const PRODUCTS_ENDPOINT = `${environment.apiUrl}/products`;

@Injectable({ providedIn: 'root' })
export class ProductService {

  constructor(private http: HttpClient) {}

  // ─── Public Queries ───────────────────────────────────────────────────────────

  fetchAll(): Observable<Product[]> {
    return this.http.get<Product[]>(PRODUCTS_ENDPOINT);
  }

  fetchById(id: string): Observable<Product> {
    return this.http.get<Product>(`${PRODUCTS_ENDPOINT}/${id}`);
  }

  fetchBySeller(sellerId: string): Observable<Product[]> {
    return this.http.get<Product[]>(`${PRODUCTS_ENDPOINT}/seller/${sellerId}`);
  }

  // ─── Seller Mutations ─────────────────────────────────────────────────────────

  create(data: ProductRequest): Observable<Product> {
    return this.http.post<Product>(PRODUCTS_ENDPOINT, data);
  }

  update(id: string, data: ProductRequest): Observable<Product> {
    return this.http.put<Product>(`${PRODUCTS_ENDPOINT}/${id}`, data);
  }

  remove(id: string): Observable<void> {
    return this.http.delete<void>(`${PRODUCTS_ENDPOINT}/${id}`);
  }

  // ─── Image Management ────────────────────────────────────────────────────────

  linkImage(productId: string, imageUrl: string): Observable<Product> {
    return this.http.post<Product>(`${PRODUCTS_ENDPOINT}/${productId}/images`, { imageUrl });
  }

  unlinkImage(productId: string, imageUrl: string): Observable<Product> {
    return this.http.request<Product>('delete', `${PRODUCTS_ENDPOINT}/${productId}/images`, {
      body: { imageUrl }
    });
  }

  // ─── Legacy Aliases ───────────────────────────────────────────────────────────

  getAllProducts(): Observable<Product[]>             { return this.fetchAll(); }
  getProductById(id: string): Observable<Product>    { return this.fetchById(id); }
  getProductsBySeller(id: string): Observable<Product[]> { return this.fetchBySeller(id); }
  createProduct(d: ProductRequest): Observable<Product> { return this.create(d); }
  updateProduct(id: string, d: ProductRequest): Observable<Product> { return this.update(id, d); }
  deleteProduct(id: string): Observable<void>        { return this.remove(id); }
  addImageToProduct(pid: string, url: string): Observable<Product> { return this.linkImage(pid, url); }
  removeImageFromProduct(pid: string, url: string): Observable<Product> { return this.unlinkImage(pid, url); }
}
