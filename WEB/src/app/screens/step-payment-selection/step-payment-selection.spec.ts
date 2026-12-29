import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';

import { StepPaymentSelection } from './step-payment-selection';
import { BookingStateService } from '../../services/BookingStateService/booking-state-service';
import { BookingService } from '../../services/BookingService/booking-service';
import { SpaceService } from '../../services/SpaceService/SpaceService';

describe('StepPaymentSelection', () => {
  let component: StepPaymentSelection;
  let fixture: ComponentFixture<StepPaymentSelection>;

  const draft = {
    spaceId: null,
    spaceName: null,
    spaceType: null,
    spaceDeposit: null,
    startDateTime: null,
    slotPrice: null,
  };
  const draftSubject = new BehaviorSubject(draft);
  const router = jasmine.createSpyObj<Router>('Router', ['navigate']);
  const bookingState = {
    snapshot: draft,
    draft$: draftSubject.asObservable(),
    patch: jasmine.createSpy('patch').and.callFake((values: Partial<typeof draft>) => {
      Object.assign(draft, values);
      draftSubject.next(draft);
    }),
  };

  beforeEach(async () => {
    Object.assign(draft, {
      spaceId: null,
      spaceName: null,
      spaceType: null,
      spaceDeposit: null,
      startDateTime: null,
      slotPrice: null,
    });
    bookingState.patch.calls.reset();
    router.navigate.calls.reset();

    await TestBed.configureTestingModule({
      imports: [StepPaymentSelection],
      providers: [
        { provide: Router, useValue: router },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: new Map([
                ['spaceId', '1'],
                ['date', '2026-12-21'],
                ['startDateTime', '2026-12-21T10:00:00'],
              ]),
            },
          },
        },
        { provide: BookingStateService, useValue: bookingState },
        {
          provide: BookingService,
          useValue: {
            getAvailability: () => of([{
              spaceId: 1,
              spaceName: 'Cancha',
              spaceType: 'Fútbol',
              startDatetime: '2026-12-21T10:00:00',
              endDatetime: '2026-12-21T11:00:00',
              price: 12000,
              available: true,
            }]),
          },
        },
        {
          provide: SpaceService,
          useValue: { getSpaceCards: () => of([{ id: 1, depositValue: 3000 }]) },
        },
      ]
    })
    .compileComponents();

    fixture = TestBed.createComponent(StepPaymentSelection);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('restores the selected slot and current price from the URL after reload', () => {
    expect(component.paymentOptions[0].amount).toBe(12000);
    expect(component.paymentOptions[1].amount).toBe(3000);
    expect(component.selectedFieldText).not.toBe('Cargando...');
  });
});
