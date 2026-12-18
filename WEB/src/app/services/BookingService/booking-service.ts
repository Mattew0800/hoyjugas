import {inject, Injectable} from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, of, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { getBookingApiUrl } from '../../config/api.config';
import { SpaceCardDTO } from '../../models/SpaceCardDTO';
import { AvailableSlotsResponse } from '../../models/AvailableSlotsResponse';
import { BookingFilterModel }
  from '../../screens/internal/models/booking-filter.model';
import { PageResponse }
  from '../../screens/internal/models/page-response.model';
import { BookingListModel }
  from '../../screens/internal/models/booking-list.model';
import { SpaceAvailabilityModel }
  from '../../screens/internal/models/space-availability.model';
import {InternalBookingRequestModel} from '../../screens/internal/models/internal-booking-request.model';
import { BookingResponseModel, BookingWebCreatedResponseModel, PaymentStatusModel } from '../../screens/internal/models/booking-response.model';
import {AuthService} from '../AuthService/auth-service';
import {BookingListDTO, Page} from '../../models/booking.model';
import {AvailabilitySummaryDTO} from '../../models/AvailabilitySummaryDTO';

@Injectable({
  providedIn: 'root'
})
export class BookingService {

  private readonly bookingApiUrl = getBookingApiUrl();
  private authService = inject(AuthService);
  constructor(
    private http: HttpClient
  ) {}

  getBookings(
    filter: BookingFilterModel
  ): Observable<PageResponse<BookingListModel>> {

    return this.http.post<PageResponse<BookingListModel>>(
      `${this.bookingApiUrl}/list`,
      filter,
      {
        withCredentials: true
      }
    );

  }

  getAvailableSlotsToday(): Observable<AvailableSlotsResponse> {

    return this.http.get<AvailableSlotsResponse>(
      `${this.bookingApiUrl}/available-slots-today`,
      {
        withCredentials: true
      }
    );

  }

  getComplexSchedule(): Observable<{
    open?: boolean;
    openingTime?: string;
    closingTime?: string;
    dayType?: string;
  } & Record<string, unknown>> {

    return this.http.get<{
      open?: boolean;
      openingTime?: string;
      closingTime?: string;
      dayType?: string;
    } & Record<string, unknown>>(
      `${this.bookingApiUrl}/schedule`,
      {
        withCredentials: true
      }
    );

  }

  getSpacesCard(): Observable<SpaceCardDTO[]> {

    return this.http.get<SpaceCardDTO[]>(
      `${this.bookingApiUrl}/spaces-card`,
      {
        withCredentials: true
      }
    );

  }

  createInternalBooking(
    request: InternalBookingRequestModel
  ): Observable<BookingResponseModel> {

    return this.http.post<BookingResponseModel>(
      `${this.bookingApiUrl}/create`,
      request,
      {
        withCredentials: true
      }
    );

  }

  cancelBooking(request: {
    bookingId: number;
    cancellationReason: string;
    employeePin?: string;
    requesterId?: number;
  }): Observable<BookingResponseModel> {

    return this.http.post<BookingResponseModel>(
      `${this.bookingApiUrl}/cancel`,
      request,
      {
        withCredentials: true
      }
    );

  }

  getAvailability(
    spaceId: number,
    date: string
  ): Observable<SpaceAvailabilityModel[]> {

    return this.http.post<SpaceAvailabilityModel[]>(
      `${this.bookingApiUrl}/availability`,
      {
        spaceId,
        date
      },
      {
        withCredentials: true
      }
    );

  }

  getBookingDetail(request: {
    bookingId: number;
  }): Observable<BookingResponseModel> {

    return this.http.post<BookingResponseModel>(
      `${this.bookingApiUrl}/detail`,
      request,
      {
        withCredentials: true
      }
    );

  }

  getMyBookings(): Observable<Page<BookingListDTO>> {
    return this.http.get<Page<BookingListDTO>>(`${this.bookingApiUrl}/my-bookings`, {
      withCredentials: true
    });
  }

  getNextBooking(): Observable<BookingResponseModel | null> {
    return this.http.get<BookingResponseModel>(`${this.bookingApiUrl}/next`, { withCredentials: true })
      .pipe(
        catchError((err) => {

          if (err && err.status === 404) {
            return of(null);
          }
          return throwError(() => err);
        })
      );
  }

  createPublicBooking(request: {
    spaceId: number;
    startDatetime: string;
    paymentMethod: 'EFECTIVO' | 'TRANSFERENCIA' | 'MERCADOPAGO' | 'DEBITO' | 'CREDITO' | 'INTERNO';
    termsAccepted: boolean;
    depositAmount: number;
    slots?: number;
  }): Observable<BookingWebCreatedResponseModel> {
    return this.http.post<BookingWebCreatedResponseModel>(
      `${this.bookingApiUrl}/public/create`,
      request,
      {
        withCredentials: true
      }
    )
  }

  availabilityNext30Days(spaceId: number): Observable<AvailabilitySummaryDTO> {
    return this.http.post<AvailabilitySummaryDTO>(
      `${this.bookingApiUrl}/availability-next-30-days`,
      { spaceId },
      { withCredentials: true }
    );
  }


  addObservation(
    bookingId: number,
    content: string
  ): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(
      `${this.bookingApiUrl}/add-observation`,
      {
        bookingId,
        content
      },
      {
        withCredentials: true
      }
    );
  }

  completeBookingPayment(request: {
    bookingId: number;
    paymentMethod: string;
    employeePin: string;
    amount: number;
    observations?: string;
  }): Observable<BookingResponseModel> {
    return this.http.post<BookingResponseModel>(
      `${this.bookingApiUrl}/complete`,
      request,
      { withCredentials: true }
    );
  }

  verifyBookingPayment(
    bookingId: number
  ): Observable<PaymentStatusModel> {
    return this.http.post<PaymentStatusModel>(
      `${this.bookingApiUrl}/verify-payment-status`,
      {
        id: bookingId,
      },
      {
        withCredentials: true,
      }
    );
  }

  getTerms(): Observable<string> {
    return this.http.get(
      `${this.bookingApiUrl}/get-terms`,
      {
        responseType: 'text'
      }
    );
  }

  getVacationsStatus(){
    return this.http.get<boolean>(`${this.bookingApiUrl}/is-on-vacation`);
  }











}
