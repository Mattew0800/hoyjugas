import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ReportsScreen } from './reports-screen';

describe('ReportsScreen', () => {
  let component: ReportsScreen;
  let fixture: ComponentFixture<ReportsScreen>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReportsScreen]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ReportsScreen);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
