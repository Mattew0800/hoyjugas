import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { HolidaysModeComponent } from './holidays-mode.component';

describe('HolidaysModeComponent', () => {
  let component: HolidaysModeComponent;
  let fixture: ComponentFixture<HolidaysModeComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [HolidaysModeComponent],
      providers: [{ provide: Router, useValue: jasmine.createSpyObj('Router', ['navigate']) }]
    })
    .compileComponents();

    fixture = TestBed.createComponent(HolidaysModeComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
