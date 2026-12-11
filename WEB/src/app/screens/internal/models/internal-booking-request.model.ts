export interface InternalBookingRequestModel {
  clientId: number;
  spaceId: number;
  startDatetime: string;
  paymentMethod: string | null;
  accountBalance: boolean;
  depositAmount: number | null;
  transactionId: string | null;
  employeePin: string;
  termsAccepted: boolean;
}
