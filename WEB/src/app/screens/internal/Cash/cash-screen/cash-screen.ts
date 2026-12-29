
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { InternalHeader } from '../../components/internal-header/internal-header';
import { InternalSideBar } from '../../components/internal-side-bar/internal-side-bar';

import { CashMovementService } from '../../../../services/CashMovementService/cash-movement-service';
import { EmployeeService } from '../../../../services/EmployeeService/employee-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

import {
  CashMovementFilterModel,
  CashMovementModel,
  CashMovementSummaryModel,
  CashMovementType,
  CashPaymentMethod
} from '../../models/cash-movement.model';

import { EmployeeModel } from '../../Employees/employee-modal/employee-modal';

@Component({
  selector: 'app-cash-screen',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    InternalHeader,
    InternalSideBar
  ],
  templateUrl: './cash-screen.html',
  styleUrl: './cash-screen.scss'
})
export class CashScreen implements OnInit {

  movements: CashMovementModel[] = [];
  employees: EmployeeModel[] = [];

  summary: CashMovementSummaryModel = {
    totalIngresos: 0,
    totalEgresos: 0,
    balance: 0
  };

  loading = false;
  loadingSummary = false;
  summaryValid = false;

  errorMessage = '';
  summaryError = '';

  dateFrom = '';
  dateTo = '';
  selectedType: CashMovementType | null = null;
  selectedPaymentMethod: CashPaymentMethod | null = null;
  selectedEmployeeId: number | null = null;

  page = 0;
  pageSize = 20;
  totalPages = 0;
  totalElements = 0;

  private movementsRequestId = 0;
  private summaryRequestId = 0;

  readonly movementTypes = [
    { value: 'TURNO', label: 'Turno' },
    { value: 'VENTA', label: 'Venta' },
    { value: 'GASTO', label: 'Gasto' },
    { value: 'DEVOLUCION', label: 'Devolución' }
  ];

  readonly paymentMethods = [
    { value: 'EFECTIVO', label: 'Efectivo' },
    { value: 'TRANSFERENCIA', label: 'Transferencia' },
    { value: 'MERCADOPAGO', label: 'Mercado Pago' },
    { value: 'DEBITO', label: 'Débito' },
    { value: 'CREDITO', label: 'Crédito' },
    { value: 'INTERNO', label: 'Interno' }
  ];

  constructor(
    private cashMovementService: CashMovementService,
    private employeeService: EmployeeService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadEmployees();
    this.loadData();
  }

  private buildFilters(): CashMovementFilterModel {
    return {
      dateFrom: this.dateFrom
        ? `${this.dateFrom}:00`
        : null,
      dateTo: this.dateTo
        ? `${this.dateTo}:59`
        : null,
      paymentMethod: this.selectedPaymentMethod,
      type: this.selectedType,
      employeeId: this.selectedEmployeeId,
      page: this.page,
      size: this.pageSize,
      sortBy: 'date',
      sortDirection: 'desc'
    };
  }

  loadData(): void {
    this.loadMovements();
    this.loadSummary();
  }

  loadMovements(): void {
    const requestId = ++this.movementsRequestId;

    this.loading = true;
    this.errorMessage = '';

    this.cashMovementService.getAllMovements(
      this.buildFilters()
    ).subscribe({
      next: response => {
        if (requestId !== this.movementsRequestId) return;

        this.movements = response.content;
        this.totalPages = response.totalPages;
        this.totalElements = response.totalElements;
        this.loading = false;
      },
      error: error => {
        if (requestId !== this.movementsRequestId) return;

        this.errorMessage = this.errorHandler.getMessage(error);
        this.loading = false;
      }
    });
  }

  loadSummary(): void {
    const requestId = ++this.summaryRequestId;

    this.loadingSummary = true;
    this.summaryValid = false;
    this.summaryError = '';

    this.cashMovementService.getSummary(
      this.buildFilters()
    ).subscribe({
      next: response => {
        if (requestId !== this.summaryRequestId) return;

        this.summary = response;
        this.summaryValid = true;
        this.loadingSummary = false;
      },
      error: error => {
        if (requestId !== this.summaryRequestId) return;

        this.summaryError = this.errorHandler.getMessage(error);
        this.summaryValid = false;
        this.loadingSummary = false;
      }
    });
  }

  loadEmployees(): void {
    this.employeeService.getActiveStaff().subscribe({
      next: response => {
        this.employees = response;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  applyFilters(): void {
    this.page = 0;
    this.loadData();
  }

  clearFilters(): void {
    this.dateFrom = '';
    this.dateTo = '';
    this.selectedType = null;
    this.selectedPaymentMethod = null;
    this.selectedEmployeeId = null;
    this.page = 0;

    this.loadData();
  }

  previousPage(): void {
    if (this.page > 0) {
      this.page--;
      this.loadMovements();
    }
  }

  nextPage(): void {
    if (this.page + 1 < this.totalPages) {
      this.page++;
      this.loadMovements();
    }
  }

  formatCurrency(value: number): string {
    return new Intl.NumberFormat('es-AR', {
      style: 'currency',
      currency: 'ARS',
      maximumFractionDigits: 2
    }).format(value || 0);
  }

  getMovementTypeLabel(type: CashMovementType): string {
    return this.movementTypes.find(item => item.value === type)?.label ?? type;
  }

  getPaymentMethodLabel(method: CashPaymentMethod): string {
    return this.paymentMethods.find(item => item.value === method)?.label ?? method;
  }

  isIncome(type: CashMovementType): boolean {
    return type === 'TURNO' || type === 'VENTA';
  }
}
