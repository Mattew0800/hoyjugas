
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';

import { ProductStockMovementHistory } from './product-stock-movement-history';

describe('ProductStockMovementHistory', () => {
  let component: ProductStockMovementHistory;
  let fixture: ComponentFixture<ProductStockMovementHistory>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductStockMovementHistory],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    }).compileComponents();

    httpTestingController = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(ProductStockMovementHistory);
    component = fixture.componentInstance;

    fixture.detectChanges();

    const request = httpTestingController.expectOne(req =>
      req.method === 'POST' &&
      req.url.endsWith('/get-movements')
    );

    request.flush({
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
