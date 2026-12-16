import { ComponentFixture, TestBed } from '@angular/core/testing';

import { AccountBalanceScreen } from './account-balance-screen';

describe('AccountBalanceScreen', () => {
  let component: AccountBalanceScreen;
  let fixture: ComponentFixture<AccountBalanceScreen>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AccountBalanceScreen]
    })
    .compileComponents();

    fixture = TestBed.createComponent(AccountBalanceScreen);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
