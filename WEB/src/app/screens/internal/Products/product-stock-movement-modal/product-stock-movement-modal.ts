
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  ProductDetailModel,
  StockMovementRequestModel,
  StockMovementType
} from '../../models/product.model';

import { ProductService } from '../../../../services/ProductService/product-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

@Component({
  selector: 'app-product-stock-movement-modal',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './product-stock-movement-modal.html',
  styleUrl: './product-stock-movement-modal.scss'
})
export class ProductStockMovementModal {

  @Input({ required: true }) product!: ProductDetailModel;
  @Output() close = new EventEmitter<boolean>();

  saving = false;
  errorMessage = '';

  form: {
    type: StockMovementType;
    quantity: number | null;
    reason: string;
    employeePin: string;
  } = {
    type: 'INGRESO',
    quantity: null,
    reason: '',
    employeePin: ''
  };

  constructor(
    private productService: ProductService,
    private errorHandler: ErrorHandlerService
  ) {}

  get resultingStock(): number | null {
    if (this.form.quantity === null || this.form.quantity < 1) {
      return null;
    }

    switch (this.form.type) {
      case 'INGRESO':
        return this.product.stock + this.form.quantity;
      case 'EGRESO':
        return this.product.stock - this.form.quantity;
      case 'AJUSTE':
        return this.form.quantity;
    }
  }

  save(): void {
    this.errorMessage = '';

    if (
      this.form.quantity === null ||
      !Number.isInteger(this.form.quantity) ||
      this.form.quantity < 1
    ) {
      this.errorMessage = 'Ingresá una cantidad válida.';
      return;
    }

    if (
      this.form.type === 'EGRESO' &&
      this.form.quantity > this.product.stock
    ) {
      this.errorMessage = 'No hay suficiente stock para realizar este egreso.';
      return;
    }

    if (!this.form.reason.trim()) {
      this.errorMessage = 'Ingresá el motivo del movimiento.';
      return;
    }

    if (!this.form.employeePin.trim()) {
      this.errorMessage = 'Ingresá tu PIN de empleado.';
      return;
    }

    const movement: StockMovementRequestModel = {
      productId: this.product.id,
      type: this.form.type,
      quantity: this.form.quantity,
      reason: this.form.reason.trim(),
      employeePin: this.form.employeePin.trim()
    };

    this.saving = true;

    this.productService.registerStockMovement(movement).subscribe({
      next: () => {
        this.saving = false;
        this.close.emit(true);
      },
      error: error => {
        this.saving = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  closeModal(): void {
    if (!this.saving) {
      this.close.emit(false);
    }
  }
}
