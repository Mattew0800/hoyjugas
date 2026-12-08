import { ComponentFixture, TestBed } from '@angular/core/testing';

import { GoodsReceiptHistory } from './goods-receipt-history';

describe('GoodsReceiptHistory', () => {
  let component: GoodsReceiptHistory;
  let fixture: ComponentFixture<GoodsReceiptHistory>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GoodsReceiptHistory]
    })
    .compileComponents();

    fixture = TestBed.createComponent(GoodsReceiptHistory);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
