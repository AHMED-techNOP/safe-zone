import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ProductService } from '../../services/product.service';
import { MediaService } from '../../services/media.service';
import { AuthService } from '../../services/auth.service';
import { ToastService } from '../../services/toast.service';
import { Product, MediaItem } from '../../models/models';

@Component({
  selector: 'app-seller-dashboard',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './seller-dashboard.component.html',
  styleUrl: './seller-dashboard.component.css'
})
export class SellerDashboardComponent implements OnInit {
  products: Product[] = [];
  productForm: FormGroup;
  showForm = false;
  editingProduct: Product | null = null;
  isLoading = true;
  isSubmitting = false;
  formError = '';
  uploadError = '';
  deleteConfirm: Product | null = null;
  selectedFiles: File[] = [];
  filePreviews: string[] = [];
  existingImages: MediaItem[] = [];

  constructor(
    private fb: FormBuilder,
    private productService: ProductService,
    private mediaService: MediaService,
    private authService: AuthService,
    private toastService: ToastService
  ) {
    this.productForm = this.fb.group({
      name: ['', Validators.required],
      description: ['', Validators.required],
      price: [0, [Validators.required, Validators.min(0.01)]],
      quantity: [0, [Validators.required, Validators.min(0)]]
    });
  }

  get totalValue(): number {
    return this.products.reduce((sum, p) => sum + (p.price * p.quantity), 0);
  }

  get totalItems(): number {
    return this.products.reduce((sum, p) => sum + p.quantity, 0);
  }

  ngOnInit() {
    this.loadProducts();
  }

  loadProducts() {
    const user = this.authService.getCurrentUser();
    if (!user) return;

    this.isLoading = true;
    this.productService.getProductsBySeller(user.userId).subscribe({
      next: (products) => {
        this.products = products;
        this.isLoading = false;
      },
      error: () => {
        this.isLoading = false;
      }
    });
  }

  onSubmit() {
    if (this.productForm.invalid) return;

    this.isSubmitting = true;
    this.formError = '';

    const productData = this.productForm.value;

    const request$ = this.editingProduct
      ? this.productService.updateProduct(this.editingProduct.id, productData)
      : this.productService.createProduct(productData);

    request$.subscribe({
      next: (product) => {
        const actionLabel = this.editingProduct ? 'updated' : 'created';
        // Upload images if any
        if (this.selectedFiles.length > 0) {
          this.uploadImages(product.id, actionLabel);
        } else {
          this.isSubmitting = false;
          this.toastService.success(`Product ${actionLabel} successfully!`);
          this.resetForm();
          this.loadProducts();
        }
      },
      error: (err) => {
        this.isSubmitting = false;
        this.formError = err.error?.error || 'Failed to save product';
        this.toastService.error(this.formError);
      }
    });
  }

  uploadImages(productId: string, actionLabel: string = 'saved') {
    let completed = 0;
    const total = this.selectedFiles.length;

    this.selectedFiles.forEach(file => {
      this.mediaService.uploadImage(file, productId).subscribe({
        next: (media) => {
          // Link image to product
          this.productService.addImageToProduct(productId, media.id).subscribe({
            next: () => {
              completed++;
              if (completed === total) {
                this.isSubmitting = false;
                this.toastService.success(`Product ${actionLabel} with images!`);
                this.resetForm();
                this.loadProducts();
              }
            },
            error: () => {
              completed++;
              if (completed === total) {
                this.isSubmitting = false;
                this.resetForm();
                this.loadProducts();
              }
            }
          });
        },
        error: (err) => {
          completed++;
          this.uploadError = err.error?.error || 'Failed to upload image';
          this.toastService.error(this.uploadError);
          if (completed === total) {
            this.isSubmitting = false;
            this.loadProducts();
          }
        }
      });
    });
  }

  editProduct(product: Product) {
    this.editingProduct = product;
    this.productForm.patchValue({
      name: product.name,
      description: product.description,
      price: product.price,
      quantity: product.quantity
    });
    this.showForm = true;
    this.selectedFiles = [];
    this.filePreviews = [];
    this.existingImages = [];

    // Load existing images for this product
    this.mediaService.getImagesByProduct(product.id).subscribe({
      next: (images) => {
        this.existingImages = images;
      },
      error: () => {
        // If media service fails, still allow editing
        this.existingImages = [];
      }
    });
  }

  removeExistingImage(image: MediaItem) {
    if (!this.editingProduct) return;

    // Remove from product's image list
    this.productService.removeImageFromProduct(this.editingProduct.id, image.id).subscribe();

    // Delete the image from media service
    this.mediaService.deleteImage(image.id).subscribe();

    // Remove from local display
    this.existingImages = this.existingImages.filter(img => img.id !== image.id);
  }

  confirmDelete(product: Product) {
    this.deleteConfirm = product;
  }

  deleteProduct(id: string) {
    this.productService.deleteProduct(id).subscribe({
      next: () => {
        this.deleteConfirm = null;
        this.toastService.success('Product deleted successfully');
        this.loadProducts();
      },
      error: (err) => {
        this.formError = err.error?.error || 'Failed to delete product';
        this.toastService.error(this.formError);
        this.deleteConfirm = null;
      }
    });
  }

  onFileSelect(event: any) {
    const files: FileList = event.target.files;
    this.addFiles(files);
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    if (event.dataTransfer?.files) {
      this.addFiles(event.dataTransfer.files);
    }
  }

  addFiles(files: FileList) {
    this.uploadError = '';
    for (let i = 0; i < files.length; i++) {
      const file = files[i];
      const validation = this.mediaService.validateFile(file);
      if (!validation.valid) {
        this.uploadError = validation.error || 'Invalid file';
        this.toastService.error(this.uploadError);
        return;
      }
      this.selectedFiles.push(file);

      // Create preview
      const reader = new FileReader();
      reader.onload = (e: any) => {
        this.filePreviews.push(e.target.result);
      };
      reader.readAsDataURL(file);
    }
  }

  removeFile(index: number) {
    this.selectedFiles.splice(index, 1);
    this.filePreviews.splice(index, 1);
  }

  cancelForm() {
    this.resetForm();
  }

  resetForm() {
    this.showForm = false;
    this.editingProduct = null;
    this.productForm.reset({ price: 0, quantity: 0 });
    this.selectedFiles = [];
    this.filePreviews = [];
    this.existingImages = [];
    this.formError = '';
    this.uploadError = '';
  }

  getImageUrl(imageId: string): string {
    if (imageId.startsWith('http')) return imageId;
    return this.mediaService.getImageUrl(imageId);
  }

  onImageError(event: any) {
    event.target.style.display = 'none';
  }

  hasImages(product: Product): boolean {
    return !!(product.imageUrls && product.imageUrls.length > 0);
  }

  getImageCount(product: Product): number {
    return product.imageUrls ? product.imageUrls.length : 0;
  }
}
