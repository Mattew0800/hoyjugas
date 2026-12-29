
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { SalesHistory } from './sales-history';
import { SaleService } from '../../../../services/SaleService/sale-service';

describe('SalesHistory', () => {
  let component: SalesHistory;
  let fixture: ComponentFixture<SalesHistory>;
  let saleService: jasmine.SpyObj<SaleService>;

  beforeEach(async () => {
    saleService = jasmine.createSpyObj<SaleService>(
      'SaleService',
      ['getAllSales']
    );

    saleService.getAllSales.and.returnValue(
      of({
        sales: [],
        totalAmount: 0,
        totalElements: 0,
        totalPages: 0,
        currentPage: 0
      })
    );

    await TestBed.configureTestingModule({
      imports: [SalesHistory],
      providers: [
        { provide: SaleService, useValue: saleService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(SalesHistory);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
