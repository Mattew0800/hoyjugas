import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CashScreen } from './cash-screen';

describe('CashScreen', () => {
  let component: CashScreen;
  let fixture: ComponentFixture<CashScreen>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CashScreen]
    })
    .compileComponents();

    fixture = TestBed.createComponent(CashScreen);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
