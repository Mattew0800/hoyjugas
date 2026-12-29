
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import {AccountBalanceService} from '../../../../services/AccountBalanceService/account-balance-service';

describe('AccountBalanceService', () => {
  let service: AccountBalanceService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AccountBalanceService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });

    service = TestBed.inject(AccountBalanceService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
