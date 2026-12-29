
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { InternalHeader } from '../../components/internal-header/internal-header';
import { InternalSideBar } from '../../components/internal-side-bar/internal-side-bar';

import { AccountBalanceService } from '../../../../services/AccountBalanceService/account-balance-service';
import { UserService } from '../../../../services/UserService/user-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

import { CustomerModel } from '../../models/user-response';
import {
  AccountDebtModel,
  AccountPaymentModel
} from '../../models/account-balance.model';

@Component({
  selector: 'app-account-balance-screen',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    InternalHeader,
    InternalSideBar
  ],
  templateUrl: './account-balance-screen.html',
  styleUrl: './account-balance-screen.scss'
})
export class AccountBalanceScreen implements OnInit {

  customers: CustomerModel[] = [];
  selectedClientId: number | null = null;
  selectedClient: CustomerModel | null = null;

  debt: AccountDebtModel | null = null;
  payments: AccountPaymentModel[] = [];

  loadingCustomers = false;
  loadingDebt = false;
  loadingHistory = false;
  processing = false;

  errorMessage = '';
  successMessage = '';

  showPaymentForm = false;
  showPinForm = false;
  actionType: 'payment' | 'toggle' | null = null;

  paymentAmount: number | null = null;
  payTotal = true;
  paymentMethod = 'EFECTIVO';
  transactionId = '';
  employeePin = '';

  private debtRequestId = 0;
  private historyRequestId = 0;

  readonly paymentMethods = [
    { value: 'EFECTIVO', label: 'Efectivo' },
    { value: 'TRANSFERENCIA', label: 'Transferencia' },
    { value: 'MERCADOPAGO', label: 'Mercado Pago' },
    { value: 'DEBITO', label: 'Débito' },
    { value: 'CREDITO', label: 'Crédito' },
    { value: 'INTERNO', label: 'Interno' }
  ];

  constructor(
    private accountBalanceService: AccountBalanceService,
    private userService: UserService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadCustomers();
  }

  loadCustomers(): void {
    this.loadingCustomers = true;
    this.errorMessage = '';

    this.userService.getClients().subscribe({
      next: customers => {
        this.customers = customers;
        this.loadingCustomers = false;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingCustomers = false;
      }
    });
  }

  selectClient(): void {
    if (this.processing) return;

    this.debtRequestId++;
    this.historyRequestId++;

    this.errorMessage = '';
    this.successMessage = '';
    this.debt = null;
    this.payments = [];
    this.loadingDebt = false;
    this.loadingHistory = false;

    this.selectedClient =
      this.customers.find(client => client.id === this.selectedClientId) ?? null;

    if (this.selectedClientId === null) return;

    this.loadDebt(this.selectedClientId);
    this.loadPaymentHistory(this.selectedClientId);
  }

  loadDebt(clientId: number | null = this.selectedClientId): void {
    if (clientId === null) return;

    const requestId = ++this.debtRequestId;

    this.loadingDebt = true;

    this.accountBalanceService.getDebt(clientId).subscribe({
      next: response => {
        if (
          requestId !== this.debtRequestId ||
          this.selectedClientId !== clientId
        ) return;

        this.debt = response;
        this.loadingDebt = false;
      },
      error: error => {
        if (
          requestId !== this.debtRequestId ||
          this.selectedClientId !== clientId
        ) return;

        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingDebt = false;
      }
    });
  }

  loadPaymentHistory(clientId: number | null = this.selectedClientId): void {
    if (clientId === null) return;

    const requestId = ++this.historyRequestId;

    this.loadingHistory = true;

    this.accountBalanceService.getPaymentHistory(clientId).subscribe({
      next: response => {
        if (
          requestId !== this.historyRequestId ||
          this.selectedClientId !== clientId
        ) return;

        this.payments = response;
        this.loadingHistory = false;
      },
      error: error => {
        if (
          requestId !== this.historyRequestId ||
          this.selectedClientId !== clientId
        ) return;

        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingHistory = false;
      }
    });
  }

  openPaymentForm(): void {
    if (this.processing || !this.debt || this.debt.totalDebt <= 0) return;

    this.paymentAmount = null;
    this.payTotal = true;
    this.paymentMethod = 'EFECTIVO';
    this.transactionId = '';
    this.employeePin = '';
    this.showPaymentForm = true;
    this.showPinForm = false;
    this.actionType = 'payment';
  }

  openToggleForm(): void {
    if (this.processing || this.selectedClientId === null) return;

    this.employeePin = '';
    this.showPaymentForm = false;
    this.showPinForm = true;
    this.actionType = 'toggle';
  }

  confirmAction(): void {
    if (this.processing) return;

    if (!this.employeePin.trim()) {
      this.errorMessage = 'Ingresá el PIN del empleado.';
      return;
    }

    if (this.actionType === 'payment') {
      this.submitPayment();
    } else if (this.actionType === 'toggle') {
      this.toggleClientAccount();
    }
  }

  private submitPayment(): void {
    const clientId = this.selectedClientId;
    const currentDebt = this.debt;

    if (clientId === null || !currentDebt || this.processing) return;

    if (
      !this.payTotal &&
      (this.paymentAmount === null || this.paymentAmount <= 0)
    ) {
      this.errorMessage = 'Ingresá un importe válido.';
      return;
    }

    if (
      !this.payTotal &&
      this.paymentAmount! > currentDebt.totalDebt
    ) {
      this.errorMessage = 'El importe no puede superar la deuda.';
      return;
    }

    this.processing = true;
    this.errorMessage = '';

    this.accountBalanceService.pay({
      clientId,
      amount: this.payTotal ? null : this.paymentAmount,
      payTotal: this.payTotal,
      paymentMethod: this.paymentMethod,
      transactionId: this.transactionId.trim() || null,
      employeePin: this.employeePin
    }).subscribe({
      next: response => {
        this.processing = false;

        if (this.selectedClientId !== clientId) return;

        this.debt = response;
        this.showPinForm = false;
        this.showPaymentForm = false;
        this.employeePin = '';
        this.successMessage = 'Pago registrado correctamente.';

        this.loadPaymentHistory(clientId);
      },
      error: error => {
        this.processing = false;

        if (this.selectedClientId !== clientId) return;

        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  private toggleClientAccount(): void {
    const clientId = this.selectedClientId;

    if (clientId === null || this.processing) return;

    this.processing = true;
    this.errorMessage = '';

    this.accountBalanceService.toggleClientAccount(
      clientId,
      this.employeePin
    ).subscribe({
      next: () => {
        this.processing = false;

        if (this.selectedClientId !== clientId) return;

        this.showPinForm = false;
        this.employeePin = '';
        this.successMessage = 'Estado de cuenta corriente actualizado.';

        this.loadDebt(clientId);
      },
      error: error => {
        this.processing = false;

        if (this.selectedClientId !== clientId) return;

        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  closeForms(): void {
    if (this.processing) return;

    this.showPaymentForm = false;
    this.showPinForm = false;
    this.actionType = null;
    this.employeePin = '';
  }

  formatCurrency(value: number): string {
    return new Intl.NumberFormat('es-AR', {
      style: 'currency',
      currency: 'ARS',
      maximumFractionDigits: 2
    }).format(value || 0);
  }

  continueToPin(): void {
    if (this.processing) return;

    if (!this.payTotal) {
      if (
        this.paymentAmount === null ||
        !Number.isFinite(this.paymentAmount) ||
        this.paymentAmount <= 0
      ) {
        this.errorMessage = 'Ingresá un importe válido.';
        return;
      }

      if (this.debt && this.paymentAmount > this.debt.totalDebt) {
        this.errorMessage = 'El importe no puede superar la deuda.';
        return;
      }
    }

    this.errorMessage = '';
    this.showPaymentForm = false;
    this.showPinForm = true;
  }
}
