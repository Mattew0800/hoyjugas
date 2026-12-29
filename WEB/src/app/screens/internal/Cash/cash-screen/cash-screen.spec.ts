
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';

import { CashScreen } from './cash-screen';

describe('CashScreen', () => {
  let component: CashScreen;
  let fixture: ComponentFixture<CashScreen>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CashScreen],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    }).compileComponents();

    httpTestingController = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(CashScreen);
    component = fixture.componentInstance;

    fixture.detectChanges();

    const requests = httpTestingController.match(request =>
      request.url.endsWith('/auth/view-current-staff') ||
      request.url.endsWith('/list') ||
      request.url.endsWith('/summary')
    );

    requests.forEach(request => {
      if (request.request.url.endsWith('/auth/view-current-staff')) {
        request.flush([]);
      } else if (request.request.url.endsWith('/list')) {
        request.flush({
          content: [],
          totalPages: 0,
          totalElements: 0,
          number: 0,
          size: 20,
          first: true,
          last: true,
          empty: true
        });
      } else if (request.request.url.endsWith('/summary')) {
        request.flush({
          totalIngresos: 0,
          totalEgresos: 0,
          balance: 0
        });
      }
    });
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
