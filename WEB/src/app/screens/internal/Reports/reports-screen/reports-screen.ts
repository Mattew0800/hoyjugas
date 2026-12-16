
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { InternalHeader } from '../../components/internal-header/internal-header';
import { InternalSideBar } from '../../components/internal-side-bar/internal-side-bar';

import { ExcelService } from '../../../../services/ExcelService/excel-service';
import { InventoryService } from '../../../../services/InventoryService/inventory-service';
import { ProductService } from '../../../../services/ProductService/product-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

import { InventoryItemModel } from '../../models/inventory.model';
import { ProductDetailModel } from '../../models/product.model';

@Component({
  selector: 'app-reports-screen',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    InternalHeader,
    InternalSideBar
  ],
  templateUrl: './reports-screen.html',
  styleUrl: './reports-screen.scss'
})
export class ReportsScreen implements OnInit {

  inventoryItems: InventoryItemModel[] = [];
  products: ProductDetailModel[] = [];

  selectedInventoryItemId: number | null = null;
  selectedProductId: number | null = null;

  cashDateFrom = '';
  cashDateTo = '';
  cashType: string | null = null;
  cashPaymentMethod: string | null = null;

  stockDateFrom = '';
  stockDateTo = '';
  stockType: string | null = null;

  loadingInventory = false;
  loadingProducts = false;

  exportingCash = false;
  exportingInventory = false;
  exportingStock = false;

  errorMessage = '';
  successMessage = '';

  constructor(
    private excelService: ExcelService,
    private inventoryService: InventoryService,
    private productService: ProductService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadInventoryItems();
    this.loadProducts();
  }

  loadInventoryItems(): void {
    this.loadingInventory = true;

    this.inventoryService.getAllItems().subscribe({
      next: response => {
        this.inventoryItems = response.filter(item => item.isActive);
        this.loadingInventory = false;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingInventory = false;
      }
    });
  }

  loadProducts(): void {
    this.loadingProducts = true;

    this.productService.getAllProducts({
      page: 0,
      size: 1000,
      sortBy: 'name',
      sortDirection: 'ASC',
      isActive: true
    }).subscribe({
      next: response => {
        this.products = response.content;
        this.loadingProducts = false;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
        this.loadingProducts = false;
      }
    });
  }

  exportCash(): void {
    this.startExport('cash');

    this.excelService.exportCash({
      dateFrom: this.cashDateFrom
        ? `${this.cashDateFrom}:00`
        : null,
      dateTo: this.cashDateTo
        ? `${this.cashDateTo}:59`
        : null,
      paymentMethod: this.cashPaymentMethod,
      type: this.cashType,
      employeeId: null,
      page: 0,
      size: 1000,
      sortBy: 'date',
      sortDirection: 'desc'
    }).subscribe({
      next: blob => this.downloadFile(blob, 'resumen-caja.xlsx'),
      error: error => this.handleExportError(error),
      complete: () => this.finishExport('cash')
    });
  }

  exportInventory(): void {
    if (!this.selectedInventoryItemId) {
      this.errorMessage = 'Seleccioná un artículo de inventario.';
      return;
    }

    this.startExport('inventory');

    this.excelService.exportInventoryMovements({
      itemId: this.selectedInventoryItemId
    }).subscribe({
      next: blob => this.downloadFile(blob, 'movimientos-inventario.xlsx'),
      error: error => this.handleExportError(error),
      complete: () => this.finishExport('inventory')
    });
  }

  exportStock(): void {
    if (!this.selectedProductId) {
      this.errorMessage = 'Seleccioná un producto.';
      return;
    }

    this.startExport('stock');

    this.excelService.exportStockMovements({
      productId: this.selectedProductId,
      type: this.stockType,
      dateFrom: this.stockDateFrom
        ? `${this.stockDateFrom}:00`
        : null,
      dateTo: this.stockDateTo
        ? `${this.stockDateTo}:59`
        : null,
      page: 0,
      size: 1000,
      sortBy: 'createdAt',
      sortDirection: 'desc'
    }).subscribe({
      next: blob => this.downloadFile(blob, 'movimientos-stock.xlsx'),
      error: error => this.handleExportError(error),
      complete: () => this.finishExport('stock')
    });
  }

  private startExport(type: 'cash' | 'inventory' | 'stock'): void {
    this.errorMessage = '';
    this.successMessage = '';

    if (type === 'cash') this.exportingCash = true;
    if (type === 'inventory') this.exportingInventory = true;
    if (type === 'stock') this.exportingStock = true;
  }

  private finishExport(type: 'cash' | 'inventory' | 'stock'): void {
    if (type === 'cash') this.exportingCash = false;
    if (type === 'inventory') this.exportingInventory = false;
    if (type === 'stock') this.exportingStock = false;
  }

  private downloadFile(blob: Blob, filename: string): void {
    if (!blob || blob.size === 0) {
      this.errorMessage = 'El archivo generado está vacío.';
      return;
    }

    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');

    link.href = url;
    link.download = filename;
    link.click();

    window.URL.revokeObjectURL(url);

    this.successMessage = 'El reporte se descargó correctamente.';
  }

  private handleExportError(error: any): void {
    this.errorMessage = this.errorHandler.getMessage(error);
    this.exportingCash = false;
    this.exportingInventory = false;
    this.exportingStock = false;
  }
}
