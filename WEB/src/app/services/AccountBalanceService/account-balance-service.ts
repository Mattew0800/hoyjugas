
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { getAccountBalanceApiUrl } from '../../config/api.config';

import {
  AccountDebtModel,
  AccountTotalDebtModel,
  AccountPaymentModel,
  PayAccountRequestModel,
  PendingRefundModel
} from '../../screens/internal/models/account-balance.model';

@Injectable({
  providedIn: 'root'
})
export class AccountBalanceService {

  private readonly apiUrl = getAccountBalanceApiUrl();

  constructor(private http: HttpClient) {}

  getDebt(clientId: number): Observable<AccountDebtModel> {
    return this.http.post<AccountDebtModel>(
      `${this.apiUrl}/debt`,
      { id: clientId },
      { withCredentials: true }
    );
  }

  getTotalDebt(clientId: number): Observable<AccountTotalDebtModel> {
    return this.http.post<AccountTotalDebtModel>(
      `${this.apiUrl}/total-debt`,
      { id: clientId },
      { withCredentials: true }
    );
  }

  pay(request: PayAccountRequestModel): Observable<AccountDebtModel> {
    return this.http.post<AccountDebtModel>(
      `${this.apiUrl}/pay`,
      request,
      { withCredentials: true }
    );
  }

  getPaymentHistory(clientId: number): Observable<AccountPaymentModel[]> {
    return this.http.post<AccountPaymentModel[]>(
      `${this.apiUrl}/payment-history`,
      { id: clientId },
      { withCredentials: true }
    );
  }

  toggleClientAccount(clientId: number, employeePin: string): Observable<any> {
    return this.http.post(
      `${this.apiUrl}/toggle-client`,
      { clientId, employeePin },
      { withCredentials: true }
    );
  }

  getPendingRefunds(): Observable<PendingRefundModel[]> {
    return this.http.get<PendingRefundModel[]>(
      `${this.apiUrl}/pending-refunds`,
      { withCredentials: true }
    );
  }
}
