import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { getAccountBalanceApiUrl } from '../../config/api.config';

export interface PendingRefundDTO {
  paymentId: number;
  bookingId: number;
  bookingNumber: string;
  clientId: number;
  clientName: string;
  amount: number;
  transactionId: string;
  createdAt: string;
}

@Injectable({
  providedIn: 'root'
})
export class AccountBalanceServiceService {
  private readonly accountBalanceApiUrl = getAccountBalanceApiUrl();

  constructor(private http: HttpClient) { }

  getPendingRefundsByClient(clientId: number): Observable<PendingRefundDTO[]> {
    return this.http.post<PendingRefundDTO[]>(
      `${this.accountBalanceApiUrl}/pending-refunds/by-client`,
      { id: clientId },
      { withCredentials: true }
    );
  }
}
