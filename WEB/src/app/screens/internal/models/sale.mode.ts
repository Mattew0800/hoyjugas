
export type PaymentMethod =
  | 'EFECTIVO'
  | 'TRANSFERENCIA'
  | 'MERCADOPAGO'
  | 'DEBITO'
  | 'CREDITO'
  | 'INTERNO';

export interface SaleItemRequestModel {
  productId: number;
  quantity: number;
}

export interface SaleRequestModel {
  clientId?: number | null;
  paymentMethod: PaymentMethod;
  notes?: string;
  employeePin: string;
  items: SaleItemRequestModel[];
}

export interface SaleItemResponseModel {
  id: number;
  productName: string;
  productCode: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface SaleResponseModel {
  id: number;
  saleNumber: string;
  date: string;
  clientName: string;
  paymentMethod: PaymentMethod;
  totalAmount: number;
  registeredByName: string;
  notes: string | null;
  items: SaleItemResponseModel[];
  stockAlerts?: string[];
}

export type SaleStatus = 'COMPLETADA' | 'CANCELADA';

export interface SaleFilterModel {
  clientId?: number | null;
  employeeId?: number | null;
  paymentMethod?: PaymentMethod | null;
  dateFrom?: string | null;
  dateTo?: string | null;
  page: number;
  size: number;
  sortBy: string;
  sortDirection: 'asc' | 'desc';
  status?: SaleStatus | null;
}

export interface SalePageResponseModel {
  sales: SaleResponseModel[];
  totalAmount: number;
  totalElements: number;
  totalPages: number;
  currentPage: number;
}

export interface SaleCancelRequestModel {
  id: number;
  employeePin: string;
}

export interface SaleResponseModel {
  id: number;
  saleNumber: string;
  date: string;
  clientName: string;
  paymentMethod: PaymentMethod;
  totalAmount: number;
  registeredByName: string;
  notes: string | null;
  items: SaleItemResponseModel[];
  stockAlerts?: string[];
  status?: SaleStatus;
}


