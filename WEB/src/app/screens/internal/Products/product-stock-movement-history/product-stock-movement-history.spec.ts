import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ProductStockMovementHistory } from './product-stock-movement-history';

describe('ProductStockMovementHistory', () => {
  let component: ProductStockMovementHistory;
  let fixture: ComponentFixture<ProductStockMovementHistory>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductStockMovementHistory]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ProductStockMovementHistory);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
