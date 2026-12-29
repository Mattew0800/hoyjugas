
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { getExcelApiUrl } from '../../config/api.config';

@Injectable({
  providedIn: 'root'
})
export class ExcelService {

  private readonly excelApiUrl = getExcelApiUrl();

  constructor(private http: HttpClient) {}

  exportCash(filters: {
    dateFrom: string | null;
    dateTo: string | null;
    paymentMethod: string | null;
    type: string | null;
    employeeId: number | null;
    page: number;
    size: number;
    sortBy: string;
    sortDirection: string;
  }): Observable<Blob> {
    return this.http.post(
      `${this.excelApiUrl}/list`,
      filters,
      { responseType: 'blob', withCredentials: true }
    );
  }

  exportInventoryMovements(filters: {
    itemId: number;
    type?: string | null;
    dateFrom?: string | null;
    dateTo?: string | null;
    page?: number;
    size?: number;
    sortBy?: string;
    sortDirection?: string;
  }): Observable<Blob> {
    return this.http.post(
      `${this.excelApiUrl}/inventory-movements`,
      filters,
      { responseType: 'blob', withCredentials: true }
    );
  }

  exportStockMovements(filters: {
    productId: number;
    type?: string | null;
    dateFrom?: string | null;
    dateTo?: string | null;
    page?: number;
    size?: number;
    sortBy?: string;
    sortDirection?: string;
  }): Observable<Blob> {
    return this.http.post(
      `${this.excelApiUrl}/stock-movements`,
      filters,
      { responseType: 'blob', withCredentials: true }
    );
  }
}
