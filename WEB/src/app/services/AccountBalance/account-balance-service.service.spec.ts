import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { AccountBalanceServiceService } from './account-balance-service.service';

describe('AccountBalanceServiceService', () => {
  let service: AccountBalanceServiceService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AccountBalanceServiceService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should request pending refunds for a client', () => {
    service.getPendingRefundsByClient(42).subscribe();

    const request = httpTestingController.expectOne(
      'http://localhost:8080/hoyjugas/account-balance/pending-refunds/by-client'
    );
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ id: 42 });
    expect(request.request.withCredentials).toBeTrue();
    request.flush([]);
  });
});
