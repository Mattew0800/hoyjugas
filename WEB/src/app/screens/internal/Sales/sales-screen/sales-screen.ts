
import { Component, OnInit, ViewChild } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { ProductListModel } from '../../models/product.model';
import { CustomerModel } from '../../models/user-response';
import { PaymentMethod, SaleResponseModel } from '../../models/sale.mode';

import { ProductService } from '../../../../services/ProductService/product-service';
import { UserService } from '../../../../services/UserService/user-service';
import { SaleService } from '../../../../services/SaleService/sale-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';
import { SalesHistory } from '../../components/sales-history/sales-history';
import { InternalHeader } from '../../components/internal-header/internal-header';
import { InternalSideBar } from '../../components/internal-side-bar/internal-side-bar';
import { TicketService } from '../../../../services/TicketService/ticket-service';

interface CartItem {
  product: ProductListModel;
  quantity: number;
}

@Component({
  selector: 'app-sales-screen',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    DatePipe,
    InternalHeader,
    InternalSideBar,
    SalesHistory
  ],
  templateUrl: './sales-screen.html',
  styleUrl: './sales-screen.scss'
})
export class SalesScreen implements OnInit {

  @ViewChild(SalesHistory)
  salesHistory?: SalesHistory;

  products: ProductListModel[] = [];
  clients: CustomerModel[] = [];
  cart: CartItem[] = [];

  searchTerm = '';
  selectedClientId: number | null = null;
  paymentMethod: PaymentMethod = 'EFECTIVO';
  notes = '';
  employeePin = '';

  loadingProducts = false;
  loadingClients = false;
  submitting = false;

  errorMessage = '';
  successMessage = '';

  printingTicket = false;

  completedSale: SaleResponseModel | null = null;

  searchingBarcode = false;

  private productRequestId = 0;

  readonly paymentMethods: { value: PaymentMethod; label: string }[] = [
    { value: 'EFECTIVO', label: 'Efectivo' },
    { value: 'TRANSFERENCIA', label: 'Transferencia' },
    { value: 'MERCADOPAGO', label: 'Mercado Pago' },
    { value: 'DEBITO', label: 'Débito' },
    { value: 'CREDITO', label: 'Crédito' },
    { value: 'INTERNO', label: 'Interno' }
  ];

  constructor(
    private productService: ProductService,
    private userService: UserService,
    private saleService: SaleService,
    private ticketService: TicketService,
    private errorHandler: ErrorHandlerService
  ) {}

  ngOnInit(): void {
    this.loadProducts();
    this.loadClients();
  }

  loadProducts(preserveError = false): void {
    if (this.submitting) {
      return;
    }

    const requestId = ++this.productRequestId;
    const search = this.searchTerm.trim();

    this.loadingProducts = true;

    if (!preserveError) {
      this.errorMessage = '';
    }

    if (!search) {
      this.loadProductPage('', 0, [], requestId, preserveError);
      return;
    }

    this.productService.searchProducts(search).subscribe({
      next: products => {
        if (requestId !== this.productRequestId) {
          return;
        }

        this.products = products;
        this.reconcileCartWithProducts(products);
        this.loadingProducts = false;
      },
      error: error => {
        if (requestId !== this.productRequestId) {
          return;
        }

        if (!preserveError) {
          this.errorMessage = this.errorHandler.getMessage(error);
        }

        this.products = [];
        this.loadingProducts = false;
      }
    });
  }

  private loadProductPage(
    search: string,
    page: number,
    accumulated: ProductListModel[],
    requestId: number,
    preserveError: boolean
  ): void {
    this.productService.getAllProducts({
      ...(search ? { search } : {}),
      isActive: true,
      page,
      size: 100,
      sortBy: 'name',
      sortDirection: 'ASC'
    }).subscribe({
      next: response => {
        if (requestId !== this.productRequestId) {
          return;
        }

        const products = [...accumulated, ...response.content];

        if (!response.last) {
          this.loadProductPage(
            search,
            page + 1,
            products,
            requestId,
            preserveError
          );
          return;
        }

        this.products = products;
        this.reconcileCartWithProducts(products);
        this.loadingProducts = false;
      },
      error: error => {
        if (requestId !== this.productRequestId) {
          return;
        }

        if (!preserveError) {
          this.errorMessage = this.errorHandler.getMessage(error);
        }

        this.loadingProducts = false;
      }
    });
  }

  private reconcileCartWithProducts(
    refreshedProducts: ProductListModel[]
  ): void {
    const updatedCart: CartItem[] = [];
    const adjustments: string[] = [];

    for (const cartItem of this.cart) {
      const refreshedProduct = refreshedProducts.find(
        product => product.id === cartItem.product.id
      );

      if (!refreshedProduct) {
        updatedCart.push(cartItem);
        continue;
      }

      if (refreshedProduct.stock <= 0) {
        adjustments.push(
          `${refreshedProduct.name} fue retirado del carrito porque no tiene stock.`
        );
        continue;
      }

      const updatedQuantity = Math.min(
        cartItem.quantity,
        refreshedProduct.stock
      );

      if (updatedQuantity < cartItem.quantity) {
        adjustments.push(
          `La cantidad de ${refreshedProduct.name} se ajustó a ${updatedQuantity} por disponibilidad de stock.`
        );
      }

      updatedCart.push({
        product: refreshedProduct,
        quantity: updatedQuantity
      });
    }

    this.cart = updatedCart;

    if (adjustments.length > 0) {
      this.errorMessage = [
        this.errorMessage,
        ...adjustments
      ].filter(Boolean).join(' ');
    }
  }

  loadClients(): void {
    this.loadingClients = true;

    this.userService.getClients(true).subscribe({
      next: response => {
        this.clients = response;
        this.loadingClients = false;
      },
      error: () => {
        this.loadingClients = false;
      }
    });
  }

  onSearchChange(): void {
    if (this.submitting) {
      return;
    }

    this.loadProducts();
  }

  addToCart(product: ProductListModel): void {
    if (this.submitting) {
      return;
    }

    this.errorMessage = '';
    this.successMessage = '';

    if (product.stock <= 0) {
      this.errorMessage = `${product.name} no tiene stock disponible.`;
      return;
    }

    const existing = this.cart.find(
      item => item.product.id === product.id
    );

    if (existing) {
      if (existing.quantity >= product.stock) {
        this.errorMessage = `Stock máximo disponible para ${product.name}: ${product.stock}.`;
        return;
      }

      existing.quantity++;
      return;
    }

    this.cart.push({ product, quantity: 1 });
  }

  increaseQuantity(item: CartItem): void {
    if (this.submitting) {
      return;
    }

    if (item.quantity >= item.product.stock) {
      this.errorMessage = `Stock máximo disponible: ${item.product.stock}.`;
      return;
    }

    item.quantity++;
    this.errorMessage = '';
  }

  decreaseQuantity(item: CartItem): void {
    if (this.submitting) {
      return;
    }

    if (item.quantity > 1) {
      item.quantity--;
    } else {
      this.removeFromCart(item);
    }

    this.errorMessage = '';
  }

  removeFromCart(item: CartItem): void {
    if (this.submitting) {
      return;
    }

    this.cart = this.cart.filter(
      cartItem => cartItem.product.id !== item.product.id
    );
  }

  get totalItems(): number {
    return this.cart.reduce(
      (total, item) => total + item.quantity,
      0
    );
  }

  get totalAmount(): number {
    return this.cart.reduce(
      (total, item) => total + item.product.salePrice * item.quantity,
      0
    );
  }

  getSubtotal(item: CartItem): number {
    return item.product.salePrice * item.quantity;
  }

  confirmSale(): void {
    if (this.submitting || this.searchingBarcode) {
      return;
    }

    this.errorMessage = '';
    this.successMessage = '';

    if (this.cart.length === 0) {
      this.errorMessage = 'Agregá al menos un producto.';
      return;
    }

    if (!this.employeePin.trim()) {
      this.errorMessage = 'Ingresá el PIN del empleado.';
      return;
    }

    const payload = {
      ...(this.selectedClientId !== null
        ? { clientId: this.selectedClientId }
        : {}),
      paymentMethod: this.paymentMethod,
      notes: this.notes.trim(),
      employeePin: this.employeePin.trim(),
      items: this.cart.map(item => ({
        productId: item.product.id,
        quantity: item.quantity
      }))
    };

    this.submitting = true;

    this.saleService.createSale(payload).subscribe({
      next: response => {
        this.completedSale = response;
        this.cart = [];
        this.employeePin = '';
        this.notes = '';
        this.selectedClientId = null;
        this.paymentMethod = 'EFECTIVO';
        this.submitting = false;
        this.loadProducts();
        this.salesHistory?.refreshAfterSale();
      },
      error: error => {
        this.errorMessage = this.errorHandler.getMessage(error);
        this.submitting = false;
        this.loadProducts(true);
      }
    });
  }

  closeCompletedSale(): void {
    this.completedSale = null;
  }

  newSale(): void {
    this.completedSale = null;
    this.errorMessage = '';
    this.successMessage = '';
  }

  printSaleTicket(): void {
    if (!this.completedSale || this.printingTicket) {
      return;
    }

    const saleId = this.completedSale.id;

    const printWindow = window.open('', '_blank');

    if (!printWindow) {
      this.errorMessage = 'El navegador bloqueó la ventana del comprobante.';
      return;
    }

    this.printingTicket = true;
    this.errorMessage = '';

    this.ticketService.getSaleTicket(saleId).subscribe({
      next: pdf => {
        const pdfUrl = URL.createObjectURL(
          new Blob([pdf], { type: 'application/pdf' })
        );

        printWindow.location.href = pdfUrl;

        setTimeout(() => URL.revokeObjectURL(pdfUrl), 60000);

        this.printingTicket = false;
      },
      error: error => {
        printWindow.close();
        this.errorMessage = this.errorHandler.getMessage(error);
        this.printingTicket = false;
      }
    });
  }


  searchByBarcode(): void {
    const barcode = this.searchTerm.trim();

    if (!barcode || this.submitting || this.searchingBarcode) {
      return;
    }

    this.searchingBarcode = true;
    this.errorMessage = '';

    this.productService.getProductByBarcode(barcode).subscribe({
      next: product => {
        this.searchingBarcode = false;
        this.searchTerm = '';

        this.loadProducts();

        if (product.stock <= 0) {
          this.errorMessage = `${product.name} no tiene stock disponible.`;
          return;
        }

        this.addToCart(product);
      },
      error: error => {
        this.searchingBarcode = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

}
