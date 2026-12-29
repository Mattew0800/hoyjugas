
export type CashMovementType =
  | 'TURNO'
  | 'VENTA'
  | 'GASTO'
  | 'DEVOLUCION';

export type CashPaymentMethod =
  | 'EFECTIVO'
  | 'TRANSFERENCIA'
  | 'MERCADOPAGO'
  | 'DEBITO'
  | 'CREDITO'
  | 'INTERNO';

export interface CashMovementFilterModel {
  dateFrom: string | null;
  dateTo: string | null;
  paymentMethod: CashPaymentMethod | null;
  type: CashMovementType | null;
  employeeId: number | null;
  page: number;
  size: number;
  sortBy: string;
  sortDirection: 'asc' | 'desc';
}

export interface CashMovementModel {
  id: number;
  receiptNumber: string;
  date: string;
  type: CashMovementType;
  paymentMethod: CashPaymentMethod;
  amount: number;
  clientOrConcept: string;
  registeredByName: string;
}

export interface CashMovementPageModel {
  content: CashMovementModel[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export interface CashMovementSummaryModel {
  totalIngresos: number;
  totalEgresos: number;
  balance: number;
}
