import { Component, OnInit } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import {
  PaymentMethod,
  SaleResponseModel,
  SaleFilterModel,
  SaleStatus
} from '../../models/sale.mode';

import { SaleService } from '../../../../services/SaleService/sale-service';
import { UserService } from '../../../../services/UserService/user-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

import { CustomerModel } from '../../models/user-response';

@Component({
  selector: 'app-sales-history',
  standalone: true,
  imports: [FormsModule, CurrencyPipe, DatePipe],
  templateUrl: './sales-history.html',
  styleUrl: './sales-history.scss'
})
export class SalesHistory implements OnInit {

  sales: SaleResponseModel[] = [];
  clients: CustomerModel[] = [];

  loading = false;
  loadingDetail = false;
  errorMessage = '';

  selectedClientId: number | null = null;
  selectedPaymentMethod: PaymentMethod | null = null;
  selectedStatus: SaleStatus = 'COMPLETADA';

  dateFrom = '';
  dateTo = '';

  currentPage = 0;
  pageSize = 10;
  totalPages = 0;
  totalElements = 0;
  totalAmount = 0;

  isAdmin = false;

  selectedSale: SaleResponseModel | null = null;

  cancellingSaleId: number | null = null;
  showCancelModal = false;
  employeePin = '';
  saleToCancel: SaleResponseModel | null = null;

  private requestId = 0;

  readonly paymentMethods: { value: PaymentMethod; label: string }[] = [
    { value: 'EFECTIVO', label: 'Efectivo' },
    { value: 'TRANSFERENCIA', label: 'Transferencia' },
    { value: 'MERCADOPAGO', label: 'Mercado Pago' },
    { value: 'DEBITO', label: 'Débito' },
    { value: 'CREDITO', label: 'Crédito' },
    { value: 'INTERNO', label: 'Interno' }
  ];

  constructor(
    private saleService: SaleService,
    private userService: UserService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.userService.getMe().subscribe({
      next: user => {
        this.isAdmin = user.role === 'ADMIN';

        if (this.isAdmin) {
          this.loadClients();
          this.loadSales();
        }
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  private loadClients(): void {
    this.userService.getClients(true).subscribe({
      next: response => {
        this.clients = response;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  loadSales(): void {

    if (!this.isAdmin) {
      return;
    }

    const requestId = ++this.requestId;

    this.loading = true;
    this.errorMessage = '';

    const filters: SaleFilterModel = {
      clientId: this.selectedClientId,
      paymentMethod: this.selectedPaymentMethod,
      dateFrom: this.dateFrom
        ? `${this.dateFrom}T00:00:00`
        : null,
      dateTo: this.dateTo
        ? `${this.dateTo}T23:59:59`
        : null,
      status: this.selectedStatus,
      page: this.currentPage,
      size: this.pageSize,
      sortBy: 'date',
      sortDirection: 'desc'
    };

    this.saleService.getAllSales(filters).subscribe({
      next: response => {
        if (requestId !== this.requestId) {
          return;
        }

        this.sales = response.sales;
        this.totalAmount = response.totalAmount;
        this.totalElements = response.totalElements;
        this.totalPages = response.totalPages;
        this.currentPage = response.currentPage;
        this.loading = false;
      },
      error: error => {
        if (requestId !== this.requestId) {
          return;
        }

        this.errorMessage = this.errorHandler.getMessage(error);
        this.loading = false;
      }
    });
  }

  search(): void {
    this.currentPage = 0;
    this.loadSales();
  }

  clearFilters(): void {
    this.selectedClientId = null;
    this.selectedPaymentMethod = null;
    this.selectedStatus = 'COMPLETADA';
    this.dateFrom = '';
    this.dateTo = '';
    this.currentPage = 0;

    this.loadSales();
  }

  previousPage(): void {
    if (this.currentPage > 0) {
      this.currentPage--;
      this.loadSales();
    }
  }

  nextPage(): void {
    if (this.currentPage + 1 < this.totalPages) {
      this.currentPage++;
      this.loadSales();
    }
  }

  openDetail(sale: SaleResponseModel): void {
    this.loadingDetail = true;
    this.selectedSale = null;

    this.saleService.getSale(sale.id).subscribe({
      next: response => {
        this.selectedSale = response;
        this.loadingDetail = false;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingDetail = false;
      }
    });
  }

  closeDetail(): void {
    if (this.cancellingSaleId !== null) {
      return;
    }

    this.selectedSale = null;
    this.showCancelModal = false;
    this.saleToCancel = null;
    this.employeePin = '';
  }
  getPaymentMethodLabel(method: PaymentMethod): string {
    return this.paymentMethods.find(item => item.value === method)?.label
      ?? method;
  }

  openCancelModal(sale: SaleResponseModel): void {
    this.saleToCancel = sale;
    this.employeePin = '';
    this.showCancelModal = true;
  }

  closeCancelModal(): void {
    if (this.cancellingSaleId !== null) {
      return;
    }

    this.showCancelModal = false;
    this.saleToCancel = null;
    this.employeePin = '';
  }

  confirmCancelSale(): void {
    if (!this.saleToCancel || !this.employeePin.trim()) {
      this.errorMessage = 'Ingresá el PIN del empleado.';
      return;
    }

    const saleId = this.saleToCancel.id;

    if (!confirm(`¿Confirmás la cancelación de la venta ${this.saleToCancel.saleNumber}?`)) {
      return;
    }

    this.cancellingSaleId = saleId;
    this.errorMessage = '';

    this.saleService.cancelSale({
      id: saleId,
      employeePin: this.employeePin.trim()
    }).subscribe({
      next: () => {
        this.cancellingSaleId = null;
        this.showCancelModal = false;
        this.saleToCancel = null;
        this.employeePin = '';

        this.loadSales();

        if (this.selectedSale?.id === saleId) {
          this.closeDetail();
        }
      },
      error: error => {
        this.cancellingSaleId = null;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  refreshAfterSale(): void {
    this.currentPage = 0;
    this.search();
  }
}
