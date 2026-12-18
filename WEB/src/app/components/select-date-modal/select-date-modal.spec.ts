import { ComponentFixture, TestBed } from '@angular/core/testing';

import { SelectDateModal } from './select-date-modal';

describe('SelectDateModal', () => {
  let component: SelectDateModal;
  let fixture: ComponentFixture<SelectDateModal>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SelectDateModal]
    })
    .compileComponents();

    fixture = TestBed.createComponent(SelectDateModal);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('only marks and selects dates provided as available', () => {
    const availableDay = 20;
    const unavailableDay = 21;
    component.availableDates = [
      `${component.currentYear}-${(component.currentMonth + 1).toString().padStart(2, '0')}-${availableDay}`
    ];

    expect(component.hasSlots(availableDay)).toBeTrue();
    expect(component.hasSlots(unavailableDay)).toBeFalse();

    component.selectDay(unavailableDay);
    expect(component.selectedDay).toBeNull();
    component.selectDay(availableDay);
    expect(component.selectedDay).toBe(availableDay);
  });
});
