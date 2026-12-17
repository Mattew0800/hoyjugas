import { Location } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { Router } from '@angular/router';
import { BookingService } from '../../services/BookingService/booking-service';

@Component({
  selector: 'app-terms',
  standalone: true,
  imports: [],
  templateUrl: './terms.component.html',
  styleUrl: './terms.component.scss'
})
export class TermsComponent implements OnInit {
  private readonly bookingService = inject(BookingService);
  private readonly location = inject(Location);
  private readonly router = inject(Router);

  terms = '';
  isLoading = true;
  hasError = false;

  goBack(): void {
    if (window.history.length > 1) {
      this.location.back();
    } else {
      void this.router.navigate(['/home']);
    }
  }

  ngOnInit(): void {
    this.loadTerms();
  }

  loadTerms(): void {
    this.isLoading = true;
    this.hasError = false;

    this.bookingService.getTerms().subscribe({
      next: (terms) => {
        this.terms = terms?.trim() ?? '';
        this.isLoading = false;
      },
      error: () => {
        this.hasError = true;
        this.isLoading = false;
      }
    });
  }
}
