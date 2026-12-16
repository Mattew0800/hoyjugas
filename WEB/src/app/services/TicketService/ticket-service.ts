
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { getTicketApiUrl } from '../../config/api.config';

@Injectable({
  providedIn: 'root'
})
export class TicketService {

  private readonly ticketApiUrl = getTicketApiUrl();

  constructor(private http: HttpClient) {}

  getSaleTicket(saleId: number): Observable<Blob> {
    return this.http.post(
      `${this.ticketApiUrl}/sale`,
      { id: saleId },
      {
        withCredentials: true,
        responseType: 'blob'
      }
    );
  }
}
