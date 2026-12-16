import { ComponentFixture, TestBed } from '@angular/core/testing';

import { PedingRefundsScreen } from './pending-refunds-screen';

describe('PedingRefundsScreen', () => {
  let component: PedingRefundsScreen;
  let fixture: ComponentFixture<PedingRefundsScreen>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PedingRefundsScreen]
    })
    .compileComponents();

    fixture = TestBed.createComponent(PedingRefundsScreen);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
