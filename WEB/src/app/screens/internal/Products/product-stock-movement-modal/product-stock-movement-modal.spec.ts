import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ProductStockMovementModal } from './product-stock-movement-modal';

describe('ProductStockMovementModal', () => {
  let component: ProductStockMovementModal;
  let fixture: ComponentFixture<ProductStockMovementModal>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductStockMovementModal]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ProductStockMovementModal);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
