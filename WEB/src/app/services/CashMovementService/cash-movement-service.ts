
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { getCashMovementApiUrl } from '../../config/api.config';

import {
  CashMovementFilterModel,
  CashMovementPageModel,
  CashMovementSummaryModel
} from '../../screens/internal/models/cash-movement.model';

@Injectable({
  providedIn: 'root'
})
export class CashMovementService {

  private readonly cashMovementApiUrl = getCashMovementApiUrl();

  constructor(private http: HttpClient) {}

  getAllMovements(
    filters: CashMovementFilterModel
  ): Observable<CashMovementPageModel> {
    return this.http.post<CashMovementPageModel>(
      `${this.cashMovementApiUrl}/list`,
      filters,
      { withCredentials: true }
    );
  }

  getSummary(
    filters: CashMovementFilterModel
  ): Observable<CashMovementSummaryModel> {
    return this.http.post<CashMovementSummaryModel>(
      `${this.cashMovementApiUrl}/summary`,
      filters,
      { withCredentials: true }
    );
  }
}
