export interface User {
  id: string;
  username: string;
  email: string;
  name: string;
  role: 'CLIENT' | 'SELLER';
  avatarUrl?: string;
}

export interface UserSession {
  userId: string;
  id: string;
  username: string;
  email: string;
  name: string;
  role: string;
  avatarUrl?: string;
}

export interface AuthResponse {
  token: string;
  userId?: string;
  username?: string;
  email?: string;
  name?: string;
  role?: string;
  avatarUrl?: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  name: string;
  role: 'CLIENT' | 'SELLER';
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface Product {
  id: string;
  name: string;
  description: string;
  price: number;
  quantity: number;
  sellerId: string;
  imageUrls: string[];
  createdAt: string;
  updatedAt: string;
}

export interface ProductRequest {
  name: string;
  description: string;
  price: number;
  quantity: number;
}

export interface MediaItem {
  id: string;
  filename: string;
  originalFilename: string;
  contentType: string;
  size: number;
  sellerId: string;
  productId: string;
  url: string;
  createdAt: string;
}
