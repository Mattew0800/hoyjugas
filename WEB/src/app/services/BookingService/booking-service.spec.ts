import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService } from '../AuthService/auth-service';

import { BookingService } from './booking-service';

describe('BookingService', () => {
  let service: BookingService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: {} }
      ]
    });
    service = TestBed.inject(BookingService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('requests the next 30 days availability for the specified space', () => {
    const spaceId = 42;

    service.availabilityNext30Days(spaceId).subscribe();

    const request = httpTestingController.expectOne(
      (req) => req.url.endsWith('/availability-next-30-days')
    );
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ spaceId });
    request.flush({ days: [] });
  });
});
