
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ReportsScreen } from './reports-screen';

import { ExcelService } from '../../../../services/ExcelService/excel-service';
import { InventoryService } from '../../../../services/InventoryService/inventory-service';
import { ProductService } from '../../../../services/ProductService/product-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';

describe('ReportsScreen', () => {
  let component: ReportsScreen;
  let fixture: ComponentFixture<ReportsScreen>;

  let excelService: jasmine.SpyObj<ExcelService>;
  let inventoryService: jasmine.SpyObj<InventoryService>;
  let productService: jasmine.SpyObj<ProductService>;
  let errorHandlerService: jasmine.SpyObj<ErrorHandlerService>;

  beforeEach(async () => {
    excelService = jasmine.createSpyObj<ExcelService>(
      'ExcelService',
      [
        'exportCash',
        'exportInventoryMovements',
        'exportStockMovements'
      ]
    );

    inventoryService = jasmine.createSpyObj<InventoryService>(
      'InventoryService',
      ['getAllItems']
    );

    productService = jasmine.createSpyObj<ProductService>(
      'ProductService',
      ['getAllProducts']
    );

    errorHandlerService = jasmine.createSpyObj<ErrorHandlerService>(
      'ErrorHandlerService',
      ['getMessage']
    );

    inventoryService.getAllItems.and.returnValue(of([]));

    productService.getAllProducts.and.returnValue(
      of({
        content: [],
        totalElements: 0,
        totalPages: 0,
        number: 0,
        size: 1000,
        first: true,
        last: true
      })
    );

    await TestBed.configureTestingModule({
      imports: [ReportsScreen],
      providers: [
        { provide: ExcelService, useValue: excelService },
        { provide: InventoryService, useValue: inventoryService },
        { provide: ProductService, useValue: productService },
        { provide: ErrorHandlerService, useValue: errorHandlerService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(ReportsScreen);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
