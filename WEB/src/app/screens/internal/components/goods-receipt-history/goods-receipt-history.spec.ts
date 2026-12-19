
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';

import { GoodsReceiptHistory } from './goods-receipt-history';

describe('GoodsReceiptHistory', () => {
  let component: GoodsReceiptHistory;
  let fixture: ComponentFixture<GoodsReceiptHistory>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GoodsReceiptHistory],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    }).compileComponents();

    httpTestingController = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(GoodsReceiptHistory);
    component = fixture.componentInstance;

    fixture.detectChanges();

    const supplierRequest = httpTestingController.expectOne(
      req => req.url.endsWith('/suppliers/list') && req.method === 'GET'
    );

    supplierRequest.flush([]);

    const receiptRequest = httpTestingController.expectOne(
      req => req.url.endsWith('/goods-receipt/list') && req.method === 'POST'
    );

    receiptRequest.flush({
      content: [],
      totalPages: 0,
      totalElements: 0,
      number: 0,
      size: 10,
      first: true,
      last: true,
      empty: true
    });
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
