
import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';

import {
  ProductDetailModel,
  StockMovementFilterModel,
  StockMovementResponseModel,
  StockMovementType
} from '../../models/product.model';

import { ProductService } from '../../../../services/ProductService/product-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

@Component({
  selector: 'app-product-stock-movement-history',
  standalone: true,
  imports: [FormsModule, DatePipe],
  templateUrl: './product-stock-movement-history.html',
  styleUrl: './product-stock-movement-history.scss'
})
export class ProductStockMovementHistory implements OnInit {

  @Input() products: ProductDetailModel[] = [];
  @Output() close = new EventEmitter<void>();

  movements: StockMovementResponseModel[] = [];

  loading = false;
  errorMessage = '';

  selectedProductId: number | null = null;
  selectedType: StockMovementType | '' = '';
  dateFrom = '';
  dateTo = '';

  currentPage = 0;
  pageSize = 10;
  totalPages = 0;
  totalElements = 0;

  constructor(
    private productService: ProductService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadMovements();
  }

  loadMovements(): void {
    this.loading = true;
    this.errorMessage = '';

    const filters: StockMovementFilterModel = {
      page: this.currentPage,
      size: this.pageSize,
      sortBy: 'createdAt',
      sortDirection: 'DESC',
      ...(this.selectedProductId !== null
        ? { productId: this.selectedProductId }
        : {}),
      ...(this.selectedType
        ? { type: this.selectedType }
        : {}),
      ...(this.dateFrom
        ? { dateFrom: `${this.dateFrom}T00:00:00` }
        : {}),
      ...(this.dateTo
        ? { dateTo: `${this.dateTo}T23:59:59` }
        : {})
    };

    this.productService.getStockMovements(filters).subscribe({
      next: response => {
        this.movements = response.content;
        this.totalElements = response.totalElements;
        this.totalPages = response.totalPages;
        this.currentPage = response.number;
        this.loading = false;
      },
      error: error => {
        this.loading = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  applyFilters(): void {
    this.currentPage = 0;
    this.loadMovements();
  }

  clearFilters(): void {
    this.selectedProductId = null;
    this.selectedType = '';
    this.dateFrom = '';
    this.dateTo = '';
    this.currentPage = 0;
    this.loadMovements();
  }

  previousPage(): void {
    if (this.currentPage > 0 && !this.loading) {
      this.currentPage--;
      this.loadMovements();
    }
  }

  nextPage(): void {
    if (this.currentPage + 1 < this.totalPages && !this.loading) {
      this.currentPage++;
      this.loadMovements();
    }
  }

  closeModal(): void {
    this.close.emit();
  }

  getMovementLabel(type: string): string {
    switch (type) {
      case 'INGRESO':
        return 'Ingreso';
      case 'EGRESO':
        return 'Egreso';
      case 'AJUSTE':
        return 'Ajuste';
      default:
        return type;
    }
  }
}
