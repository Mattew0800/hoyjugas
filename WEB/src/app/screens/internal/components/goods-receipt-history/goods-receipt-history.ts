import { Component, OnInit } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { GoodsReceiptService } from '../../../../services/GoodsReciptService/goods-recipt-service';
import { SupplierService } from '../../../../services/SupplierService/supplier-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

import {
  GoodsReceiptFilter,
  GoodsReceiptResponse,
  GoodsReceiptPaymentMethod
} from '../../models/goods-recipt.model';

import { SupplierModel } from '../../models/supplier.model';

@Component({
  selector: 'app-goods-receipt-history',
  standalone: true,
  imports: [FormsModule, CurrencyPipe, DatePipe],
  templateUrl: './goods-receipt-history.html',
  styleUrl: './goods-receipt-history.scss'
})
export class GoodsReceiptHistory implements OnInit {

  receipts: GoodsReceiptResponse[] = [];
  suppliers: SupplierModel[] = [];

  loading = false;
  errorMessage = '';

  selectedSupplierId: number | null = null;
  dateFrom = '';
  dateTo = '';

  currentPage = 0;
  pageSize = 10;
  totalPages = 0;
  totalElements = 0;

  selectedReceipt: GoodsReceiptResponse | null = null;
  loadingDetail = false;

  private requestId = 0;

  constructor(
    private receiptService: GoodsReceiptService,
    private supplierService: SupplierService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadSuppliers();
    this.loadReceipts();
  }

  private loadSuppliers(): void {
    this.supplierService.getAllSuppliers().subscribe({
      next: response => {
        this.suppliers = response;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  loadReceipts(): void {
    const requestId = ++this.requestId;

    this.loading = true;
    this.errorMessage = '';

    const filters: GoodsReceiptFilter = {
      supplierId: this.selectedSupplierId,
      dateFrom: this.dateFrom
        ? `${this.dateFrom}T00:00:00`
        : null,
      dateTo: this.dateTo
        ? `${this.dateTo}T23:59:59`
        : null,
      page: this.currentPage,
      size: this.pageSize,
      sortBy: 'date',
      sortDirection: 'desc'
    };

    this.receiptService.getAll(filters).subscribe({
      next: response => {
        if (requestId !== this.requestId) {
          return;
        }

        this.receipts = response.content;
        this.totalPages = response.totalPages;
        this.totalElements = response.totalElements;
        this.loading = false;
      },
      error: error => {
        if (requestId !== this.requestId) {
          return;
        }

        this.loading = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  search(): void {
    this.currentPage = 0;
    this.loadReceipts();
  }

  clearFilters(): void {
    this.selectedSupplierId = null;
    this.dateFrom = '';
    this.dateTo = '';
    this.currentPage = 0;

    this.loadReceipts();
  }

  previousPage(): void {
    if (this.currentPage > 0) {
      this.currentPage--;
      this.loadReceipts();
    }
  }

  nextPage(): void {
    if (this.currentPage + 1 < this.totalPages) {
      this.currentPage++;
      this.loadReceipts();
    }
  }

  openDetail(receipt: GoodsReceiptResponse): void {
    this.loadingDetail = true;
    this.selectedReceipt = null;

    this.receiptService.getById(receipt.id).subscribe({
      next: response => {
        this.selectedReceipt = response;
        this.loadingDetail = false;
      },
      error: error => {
        this.loadingDetail = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  closeDetail(): void {
    this.selectedReceipt = null;
  }

  getPaymentMethodLabel(method: string): string {
    const labels: Record<string, string> = {
      EFECTIVO: 'Efectivo',
      TRANSFERENCIA: 'Transferencia',
      MERCADOPAGO: 'Mercado Pago',
      DEBITO: 'Débito',
      CREDITO: 'Crédito',
      INTERNO: 'Interno'
    };

    return labels[method] ?? method;
  }
}
