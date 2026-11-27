import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatChipsModule } from '@angular/material/chips';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatDividerModule } from '@angular/material/divider';
import { ProductService } from '../../services/product.service';
import { MediaService } from '../../services/media.service';
import { NotFoundComponent } from '../not-found/not-found.component';
import { Product } from '../../models/models';

@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatChipsModule,
    MatProgressSpinnerModule,
    MatDividerModule,
    NotFoundComponent
  ],
  templateUrl: './product-detail.component.html',
  styleUrl: './product-detail.component.css'
})
export class ProductDetailComponent implements OnInit {
  product: Product | null = null;
  isLoading = true;
  notFound = false;
  errorMessage = '';
  selectedImage: string | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private productService: ProductService,
    private mediaService: MediaService
  ) {}

  ngOnInit() {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) {
      this.notFound = true;
      this.isLoading = false;
      return;
    }

    this.productService.getProductById(id).subscribe({
      next: (product) => {
        this.product = product;
        if (product.imageUrls && product.imageUrls.length > 0) {
          this.selectedImage = product.imageUrls[0];
        }
        this.isLoading = false;
      },
      error: (err) => {
        this.isLoading = false;
        if (err.status === 404) {
          this.notFound = true;
        } else {
          this.errorMessage = err.error?.error || 'Failed to load product';
        }
      }
    });
  }

  getImageUrl(imageId: string): string {
    if (imageId.startsWith('http')) return imageId;
    return this.mediaService.getImageUrl(imageId);
  }

  selectImage(imageId: string) {
    this.selectedImage = imageId;
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return 'N/A';
    try {
      return new Date(dateStr).toLocaleDateString('en-US', {
        year: 'numeric', month: 'short', day: 'numeric'
      });
    } catch {
      return dateStr;
    }
  }

  downloadSelectedImage() {
    if (!this.selectedImage || !this.product) return;
    const filename = `${this.product.name.toLowerCase().replace(/[^a-z0-9]/g, '_')}_image.jpg`;
    this.mediaService.downloadImage(this.selectedImage, filename);
  }

  onImageError(event: any) {
    event.target.style.display = 'none';
  }

  onThumbError(event: any) {
    event.target.parentElement.style.display = 'none';
  }
}
