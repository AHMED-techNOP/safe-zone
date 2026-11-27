import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-not-found',
  standalone: true,
  imports: [CommonModule, RouterLink, MatButtonModule, MatIconModule],
  templateUrl: './not-found.component.html',
  styleUrl: './not-found.component.css'
})
export class NotFoundComponent {
  @Input() code: number = 404;
  @Input() title: string = 'Page Not Found';
  @Input() message: string = "The page you're looking for doesn't exist or has been moved.";
  @Input() showBack: boolean = true;

  constructor(private router: Router) {}

  goBack() {
    this.router.navigate(['/products']);
  }
}
