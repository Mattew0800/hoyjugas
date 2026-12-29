
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { ProductStockMovementModal } from './product-stock-movement-modal';
import { ProductDetailModel } from '../../models/product.model';

describe('ProductStockMovementModal', () => {
  let component: ProductStockMovementModal;
  let fixture: ComponentFixture<ProductStockMovementModal>;

  const productFixture: ProductDetailModel = {
    id: 1,
    internalCode: 'PROD-001',
    barcode: null,
    name: 'Producto de prueba',
    cost: 100,
    salePrice: 150,
    profit: 50,
    stock: 10,
    minimumStock: 2,
    lowStock: false,
    isActive: true,
    categoryName: 'General',
    supplierName: null,
    discount: 0
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductStockMovementModal],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(ProductStockMovementModal);
    component = fixture.componentInstance;

    fixture.componentRef.setInput('product', productFixture);

    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
