
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin, of } from 'rxjs';
import { finalize, map, switchMap } from 'rxjs/operators';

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

    this.inventoryService.getAllItems().pipe(
      finalize(() => {
        this.loadingInventory = false;
      })
    ).subscribe({
      next: response => {
        this.inventoryItems = response.filter(item => item.isActive);
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  loadProducts(): void {
    this.loadingProducts = true;

    const filters = {
      size: 1000,
      sortBy: 'name',
      sortDirection: 'ASC',
      isActive: true
    };

    this.productService.getAllProducts({
      ...filters,
      page: 0
    }).pipe(
      switchMap(firstPage => {
        const remainingPages = Array.from(
          { length: Math.max(0, firstPage.totalPages - 1) },
          (_, index) => index + 1
        );

        if (remainingPages.length === 0) {
          return of(firstPage.content);
        }

        return forkJoin(
          remainingPages.map(page =>
            this.productService.getAllProducts({
              ...filters,
              page
            })
          )
        ).pipe(
          map(pages => [
            ...firstPage.content,
            ...pages.flatMap(page => page.content)
          ])
        );
      }),
      finalize(() => {
        this.loadingProducts = false;
      })
    ).subscribe({
      next: products => {
        this.products = products;
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  exportCash(): void {
    if (this.exportingCash) return;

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
    }).pipe(
      finalize(() => this.finishExport('cash'))
    ).subscribe({
      next: blob => {
        this.downloadFile(blob, 'resumen-caja.xlsx');
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  exportInventory(): void {
    if (this.exportingInventory) return;

    if (this.selectedInventoryItemId === null) {
      this.errorMessage = 'Seleccioná un artículo de inventario.';
      return;
    }

    this.startExport('inventory');

    this.excelService.exportInventoryMovements({
      itemId: this.selectedInventoryItemId
    }).pipe(
      finalize(() => this.finishExport('inventory'))
    ).subscribe({
      next: blob => {
        this.downloadFile(blob, 'movimientos-inventario.xlsx');
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  exportStock(): void {
    if (this.exportingStock) return;

    if (this.selectedProductId === null) {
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
    }).pipe(
      finalize(() => this.finishExport('stock'))
    ).subscribe({
      next: blob => {
        this.downloadFile(blob, 'movimientos-stock.xlsx');
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
      }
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
}
