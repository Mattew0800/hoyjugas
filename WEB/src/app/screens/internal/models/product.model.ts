export interface ProductRequestModel {
  internalCode: string;
  barcode?: string;
  name: string;
  cost: number;
  salePrice: number;
  minimumStock: number;
  categoryId: number;
  supplierId?: number;
}

export interface ProductUpdateRequestModel extends ProductRequestModel {
  id: number;
}

export interface ProductDetailModel {
  id: number;
  internalCode: string;
  barcode: string | null;
  name: string;
  cost: number;
  salePrice: number;
  profit: number;
  stock: number;
  minimumStock: number;
  lowStock: boolean;
  isActive: boolean;
  categoryName: string;
  supplierName: string | null;
  discount: number;
}

export interface ProductListModel {
  id: number;
  internalCode: string;
  barcode: string | null;
  name: string;
  salePrice: number;
  stock: number;
  lowStock: boolean;
  categoryName: string;
}

export interface ProductFilterModel {
  categoryId?: number;
  supplierId?: number;
  search?: string;
  lowStock?: boolean;
  isActive?: boolean;
  page: number;
  size: number;
  sortBy: string;
  sortDirection: string;
}

export interface ProductPageModel {
  content: ProductDetailModel[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export type StockMovementType = 'INGRESO' | 'EGRESO' | 'AJUSTE';

export interface StockMovementRequestModel {
  productId: number;
  type: StockMovementType;
  quantity: number;
  reason: string;
  employeePin: string;
}

export interface StockMovementFilterModel {
  productId?: number;
  type?: StockMovementType;
  dateFrom?: string;
  dateTo?: string;
  page: number;
  size: number;
  sortBy: string;
  sortDirection: string;
}

export interface StockMovementResponseModel {
  id: number;
  movementNumber: string;
  productName: string;
  productCode: string;
  type: StockMovementType;
  quantity: number;
  stockBefore: number;
  stockAfter: number;
  reason: string;
  registeredByName: string;
  createdAt: string;
}

export interface StockMovementPageModel {
  content: StockMovementResponseModel[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}
