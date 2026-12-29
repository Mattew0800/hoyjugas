
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';

import { PendingRefundsScreen } from './pending-refunds-screen';

describe('PendingRefundsScreen', () => {
  let component: PendingRefundsScreen;
  let fixture: ComponentFixture<PendingRefundsScreen>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PendingRefundsScreen],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    }).compileComponents();

    httpTestingController = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(PendingRefundsScreen);
    component = fixture.componentInstance;

    fixture.detectChanges();

    const request = httpTestingController.expectOne(req =>
      req.method === 'GET' &&
      req.url.endsWith('/account-balance/pending-refunds')
    );

    request.flush([]);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
