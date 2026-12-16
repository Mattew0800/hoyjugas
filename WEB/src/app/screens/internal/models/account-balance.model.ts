
export interface AccountDebtBookingModel {
  bookingId: number;
  bookingNumber: string;
  spaceName: string;
  startDatetime: string;
  totalAmount: number;
  paidAmount: number;
  pendingAmount: number;
}

export interface AccountDebtModel {
  clientId: number;
  clientName: string;
  accountClient: boolean;
  totalDebt: number;
  bookingsLeftToPay: AccountDebtBookingModel[];
}

export interface AccountTotalDebtModel {
  totalDebt: number;
}

export interface PayAccountRequestModel {
  clientId: number;
  amount: number | null;
  payTotal: boolean;
  paymentMethod: string;
  transactionId: string | null;
  employeePin: string;
}

export interface AccountPaymentModel {
  id: number;
  amount: number;
  paymentMethod: string;
  createdAt: string;
  client: {
    id: number;
    name: string;
  };
  collectedBy: {
    id: number;
    name: string;
  };
}

export interface PendingRefundModel {
  id: number;
  type: string;
  method: string;
  status: string;
  amount: number;
  transactionId: string | null;
  depositAmount: number | null;
  paymentMethod: string | null;
  notes: string | null;
  createdAt: string;
}
