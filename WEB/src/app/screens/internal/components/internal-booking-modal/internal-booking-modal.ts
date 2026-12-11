import { Component, EventEmitter, Input, Output, OnInit } from '@angular/core';
import {
  FormControl,
  FormGroup, FormsModule,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import {UserService} from '../../../../services/UserService/user-service';
import {SpaceService} from '../../../../services/SpaceService/SpaceService';
import {CustomerModel} from '../../models/user-response';
import {SpaceListModel} from '../../models/space-list-model';
import { BookingService } from '../../../../services/BookingService/booking-service';
import { ErrorHandlerService } from '../../../../services/ErrorHandlerService/error-handler.service';
import { RecurringBookingService } from '../../../../services/RecurringBookingService/recurring-booking-service';
import { InternalBookingRequestModel } from '../../models/internal-booking-request.model';
import { RecurringBookingPreviewModel } from '../../models/recurring-booking-preview.model';
import { RecurringBookingRequestModel } from '../../models/recurring-booking-request.model';

@Component({
  selector: 'app-internal-booking-modal',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule],
  templateUrl: './internal-booking-modal.html',
  styleUrl: './internal-booking-modal.scss'
})
export class InternalBookingModal implements OnInit {

  @Input() selectedDate!: Date;
  @Input() initialSpaceId: number | null = null;
  @Input() initialStartTime: string | null = null;

  @Output() close = new EventEmitter<void>();
  @Output() bookingCreated = new EventEmitter<void>();

  form: FormGroup;
  errorMessage = '';
  loading = false;
  bookingType: 'single' | 'recurring' = 'single';
  paymentType: 'deposit' | 'full' = 'deposit';
  previewLoading = false;
  previewVisible = false;
  previewConfirmed = false;
  preview: RecurringBookingPreviewModel | null = null;

  clients: CustomerModel[] = [];
  spaces: SpaceListModel[] = [];

  clientSearch = '';
  spaceSearch = '';

  filteredClients: CustomerModel[] = [];
  filteredSpaces: SpaceListModel[] = [];

  selectedClient: CustomerModel | null = null;
  selectedSpace: SpaceListModel | null = null;

  clientsLoading = false;
  spacesLoading = false;

  constructor(
    private bookingService: BookingService,
    private errorHandler: ErrorHandlerService,
    private recurringBookingService: RecurringBookingService,
    private userService: UserService,
    private spaceService: SpaceService
  ) {
    this.form = new FormGroup({
      clientId: new FormControl<number | null>(null, [
        Validators.required
      ]),
      spaceId: new FormControl<number | null>(null, [
        Validators.required
      ]),
      startDatetime: new FormControl('', [
        Validators.required
      ]),
      startDate: new FormControl('', [
        Validators.required
      ]),
      startTime: new FormControl('', [
        Validators.required
      ]),
      intervalWeeks: new FormControl(1, [
        Validators.required
      ]),
      endDate: new FormControl('', [
        Validators.required
      ]),
      paymentMethod: new FormControl('', [
        Validators.required
      ]),
      depositAmount: new FormControl<number | null>(null),
      transactionId: new FormControl(''),
      employeePin: new FormControl('', [
        Validators.required
      ]),
      termsAccepted: new FormControl(false, [
        Validators.requiredTrue
      ])
    });

    this.setBookingType('single');
  }

  ngOnInit(): void {
    this.initializeStartDate();
    this.initializeSelectedDateTime();
    this.loadClients();
    this.loadSpaces();
  }

  private loadClients(): void {
    this.clientsLoading = true;

    this.userService.getClients(true).subscribe({
      next: clients => {
        this.clients = clients;
        this.filteredClients = [];
        this.clientsLoading = false;
      },
      error: error => {
        console.error('Error cargando clientes:', error);
        this.clientsLoading = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  private loadSpaces(): void {
    this.spacesLoading = true;

    this.spaceService.getAllActiveSpaces().subscribe({
      next: spaces => {
        this.spaces = spaces;
        this.filteredSpaces = [];
        this.spacesLoading = false;

        if (this.initialSpaceId !== null) {
          const selectedSpace = this.spaces.find(
            space => space.id === this.initialSpaceId
          );

          if (selectedSpace) {
            this.selectSpace(selectedSpace);
          } else {
            this.errorMessage = 'No se encontró la cancha seleccionada.';
          }
        }
      },
      error: error => {
        this.spacesLoading = false;
        this.errorMessage = this.errorHandler.getMessage(error);
      }
    });
  }

  searchClients(): void {
    const search = this.clientSearch.trim().toLowerCase();

    this.selectedClient = null;
    this.form.get('clientId')?.setValue(null);

    if (!search) {
      this.filteredClients = [];
      return;
    }

    const normalizedSearch = search.replace(/\s+/g, ' ');

    this.filteredClients = this.clients
      .filter(client => {
        const name = (client.name ?? '').toLowerCase();
        const dni = (client.dni ?? '').toString().toLowerCase();
        const phone = (client.phone ?? '').toString().toLowerCase();

        return (
          name.includes(normalizedSearch) ||
          dni.includes(normalizedSearch) ||
          phone.includes(normalizedSearch)
        );
      })
      .slice(0, 10);
  }

  selectClient(client: CustomerModel): void {
    this.selectedClient = client;
    this.clientSearch = `${client.name} — DNI: ${client.dni}`;
    this.form.get('clientId')?.setValue(client.id);
    this.filteredClients = [];
  }

  searchSpaces(): void {
    const name = this.spaceSearch.trim().toLowerCase();

    this.selectedSpace = null;
    this.form.get('spaceId')?.setValue(null);

    if (!name) {
      this.filteredSpaces = [];
      return;
    }

    this.filteredSpaces = this.spaces
      .filter(space => space.name.toLowerCase().includes(name))
      .slice(0, 10);
  }

  selectSpace(space: SpaceListModel): void {
    this.selectedSpace = space;
    this.spaceSearch = space.name;
    this.form.get('spaceId')?.setValue(space.id);
    this.filteredSpaces = [];
  }

  private initializeStartDate(): void {
    if (!this.selectedDate) {
      return;
    }

    const date = new Date(this.selectedDate);
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');

    const formattedDate = `${year}-${month}-${day}`;

    this.form.get('startDate')?.setValue(formattedDate);
  }

  private initializeSelectedDateTime(): void {
    if (!this.selectedDate || !this.initialStartTime) {
      return;
    }

    const date = this.formatDate(this.selectedDate);
    const datetime = `${date}T${this.initialStartTime}`;

    this.form.patchValue({
      startDatetime: datetime,
      startDate: date,
      startTime: this.initialStartTime
    });
  }

  private formatDate(date: Date): string {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');

    return `${year}-${month}-${day}`;
  }

  closeModal(): void {
    if (this.loading || this.previewLoading) {
      return;
    }

    this.close.emit();
  }

  setBookingType(
    type: 'single' | 'recurring'
  ): void {
    this.bookingType = type;
    this.errorMessage = '';

    if (
      type === 'recurring' &&
      this.form.get('paymentMethod')?.value === 'CUENTA_CORRIENTE'
    ) {
      this.form.get('paymentMethod')?.setValue('');
    }

    this.previewVisible = false;
    this.previewConfirmed = false;
    this.preview = null;

    const startDatetime = this.form.get('startDatetime');
    const startDate = this.form.get('startDate');
    const startTime = this.form.get('startTime');
    const intervalWeeks = this.form.get('intervalWeeks');
    const endDate = this.form.get('endDate');

    if (type === 'single') {
      startDatetime?.setValidators([
        Validators.required
      ]);

      startDate?.clearValidators();
      startTime?.clearValidators();
      intervalWeeks?.clearValidators();
      endDate?.clearValidators();
    } else {
      startDatetime?.clearValidators();

      startDate?.setValidators([
        Validators.required
      ]);

      startTime?.setValidators([
        Validators.required
      ]);

      intervalWeeks?.setValidators([
        Validators.required
      ]);

      endDate?.setValidators([
        Validators.required
      ]);
    }

    startDatetime?.updateValueAndValidity();
    startDate?.updateValueAndValidity();
    startTime?.updateValueAndValidity();
    intervalWeeks?.updateValueAndValidity();
    endDate?.updateValueAndValidity();
  }

  setPaymentType(
    type: 'deposit' | 'full'
  ): void {
    this.paymentType = type;
    this.errorMessage = '';
  }

  save(): void {
    if (this.loading || this.previewLoading) {
      return;
    }

    this.errorMessage = '';

    if (this.bookingType === 'single') {
      this.saveSingleBooking();
      return;
    }

    this.previewRecurringBooking();
  }

  private saveSingleBooking(): void {
    if (!this.validateSingleBookingForm()) {
      return;
    }

    this.errorMessage = '';
    this.loading = true;

    if (
      this.form.get('paymentMethod')?.value === 'CUENTA_CORRIENTE'
    ) {
      this.createSingleBooking(null);
      return;
    }

    if (this.paymentType === 'deposit') {
      this.createSingleBooking(null);
      return;
    }

    this.getSingleBookingPrice().subscribe({
      next: price => {
        this.createSingleBooking(price);
      },
      error: error => {
        this.loading = false;
        this.errorMessage =
          this.errorHandler.getMessage(error);
      }
    });
  }

  private getSingleBookingPrice(): Observable<number> {
    const spaceId = this.form.get('spaceId')?.value;
    const startDatetime = this.form.get('startDatetime')?.value;

    if (!spaceId || !startDatetime) {
      throw new Error(
        'No se pudo determinar la cancha o el horario.'
      );
    }

    const date = startDatetime.substring(0, 10);

    return this.bookingService
      .getAvailability(spaceId, date)
      .pipe(
        map(slots => {
          const slot = slots.find(
            item => item.startDatetime === startDatetime
          );

          if (!slot) {
            throw new Error(
              'No se encontró el horario seleccionado.'
            );
          }

          if (!slot.available) {
            throw new Error(
              'El horario seleccionado ya no está disponible.'
            );
          }

          return slot.price;
        })
      );
  }

  private createSingleBooking(
    depositAmount: number | null
  ): void {
    const formValue = this.form.value;
    const accountBalance =
      formValue.paymentMethod === 'CUENTA_CORRIENTE';

    const request: InternalBookingRequestModel = {
      clientId: formValue.clientId,
      spaceId: formValue.spaceId,
      startDatetime: formValue.startDatetime,
      paymentMethod: accountBalance
        ? null
        : formValue.paymentMethod,
      accountBalance,
      depositAmount: accountBalance ? null : depositAmount,
      transactionId: accountBalance
        ? null
        : formValue.transactionId || null,
      employeePin: formValue.employeePin,
      termsAccepted: formValue.termsAccepted
    };

    this.bookingService
      .createInternalBooking(request)
      .subscribe({
        next: () => {
          this.loading = false;
          this.bookingCreated.emit();
          this.close.emit();
        },
        error: error => {
          this.loading = false;
          this.errorMessage =
            this.errorHandler.getMessage(error);
        }
      });
  }

  private buildRecurringBookingRequest(
    depositAmount?: number
  ): RecurringBookingRequestModel {
    const formValue = this.form.value;

    return {
      clientId: formValue.clientId,
      spaceId: formValue.spaceId,
      startDate: formValue.startDate,
      startTime: formValue.startTime,
      intervalWeeks:
        Number(formValue.intervalWeeks),
      endDate: formValue.endDate,
      termsAccepted:
      formValue.termsAccepted,
      depositAmount:
        depositAmount ?? formValue.depositAmount,
      paymentMethod:
      formValue.paymentMethod,
      transactionId:
        formValue.transactionId || null,
      employeePin:
      formValue.employeePin
    };
  }

  private previewRecurringBooking(): void {
    if (!this.validateRecurringForm()) {
      return;
    }

    this.errorMessage = '';
    this.previewLoading = true;

    const request =
      this.buildRecurringBookingRequest();

    this.recurringBookingService
      .previewRecurringBooking(request)
      .subscribe({
        next: response => {
          this.previewLoading = false;
          this.preview = response;
          this.previewVisible = true;
          this.previewConfirmed = false;
        },
        error: error => {
          this.previewLoading = false;
          this.errorMessage =
            this.errorHandler.getMessage(error);
        }
      });
  }

  confirmRecurringBooking(): void {
    if (!this.preview) {
      return;
    }

    if (this.getPreviewConflictCount() > 0) {
      this.errorMessage =
        'Hay turnos que se superponen con otras reservas. Corregí los conflictos antes de confirmar.';
      return;
    }

    this.previewConfirmed = true;
    this.errorMessage = '';

    this.createRecurringBooking();
  }

  private createRecurringBooking(): void {
    if (!this.validateRecurringForm()) {
      return;
    }

    if (!this.preview) {
      return;
    }

    const requiredDeposit =
      this.preview.firstDepositAmount;

    if (
      requiredDeposit === null ||
      requiredDeposit === undefined
    ) {
      this.errorMessage =
        'No se pudo determinar el monto de la seña necesaria.';
      return;
    }

    this.errorMessage = '';
    this.loading = true;

    const request =
      this.buildRecurringBookingRequest(
        requiredDeposit
      );

    this.recurringBookingService
      .createRecurringBooking(request)
      .subscribe({
        next: () => {
          this.loading = false;
          this.bookingCreated.emit();
          this.close.emit();
        },
        error: error => {
          this.loading = false;
          this.previewConfirmed = false;
          this.errorMessage =
            this.errorHandler.getMessage(error);
        }
      });
  }

  private validateSingleBookingForm(): boolean {
    const requiredFields = [
      'clientId',
      'spaceId',
      'startDatetime',
      'paymentMethod',
      'employeePin',
      'termsAccepted'
    ];

    if (!this.validateFields(requiredFields)) {
      return false;
    }

    const clientId = this.form.get('clientId')?.value;
    const spaceId = this.form.get('spaceId')?.value;
    const startDatetime = this.form.get('startDatetime')?.value;
    const paymentMethod = this.form.get('paymentMethod')?.value;
    const employeePin = this.form.get('employeePin')?.value;
    const termsAccepted = this.form.get('termsAccepted')?.value;

    if (
      !Number.isInteger(clientId) ||
      clientId <= 0
    ) {
      this.errorMessage =
        'El ID del cliente debe ser un número entero mayor a 0.';
      return false;
    }

    if (
      !Number.isInteger(spaceId) ||
      spaceId <= 0
    ) {
      this.errorMessage =
        'El ID de la cancha debe ser un número entero mayor a 0.';
      return false;
    }

    if (!this.isValidDateTime(startDatetime)) {
      this.errorMessage =
        'Ingresá una fecha y hora válidas.';
      return false;
    }

    if (
      new Date(startDatetime).getTime() <=
      new Date().getTime()
    ) {
      this.errorMessage =
        'El turno debe comenzar en una fecha y hora futuras.';
      return false;
    }

    if (
      ![
        'EFECTIVO',
        'TRANSFERENCIA',
        'MERCADOPAGO',
        'CUENTA_CORRIENTE'
      ].includes(paymentMethod)
    ) {
      this.errorMessage =
        'Seleccioná un método de pago válido.';
      return false;
    }

    if (
      typeof employeePin !== 'string' ||
      !employeePin.trim()
    ) {
      this.errorMessage =
        'Ingresá el PIN del empleado.';
      return false;
    }

    if (termsAccepted !== true) {
      this.errorMessage =
        'El cliente debe aceptar los términos y condiciones.';
      return false;
    }

    return true;
  }

  private validateRecurringForm(): boolean {
    const requiredFields = [
      'clientId',
      'spaceId',
      'startDate',
      'startTime',
      'intervalWeeks',
      'endDate',
      'paymentMethod',
      'employeePin',
      'termsAccepted'
    ];

    if (!this.validateFields(requiredFields)) {
      return false;
    }

    const clientId = this.form.get('clientId')?.value;
    const spaceId = this.form.get('spaceId')?.value;
    const startDate = this.form.get('startDate')?.value;
    const startTime = this.form.get('startTime')?.value;
    const intervalWeeks =
      Number(this.form.get('intervalWeeks')?.value);
    const endDate = this.form.get('endDate')?.value;
    const paymentMethod =
      this.form.get('paymentMethod')?.value;
    const employeePin =
      this.form.get('employeePin')?.value;
    const termsAccepted =
      this.form.get('termsAccepted')?.value;

    if (
      !Number.isInteger(clientId) ||
      clientId <= 0
    ) {
      this.errorMessage =
        'El ID del cliente debe ser un número entero mayor a 0.';
      return false;
    }

    if (
      !Number.isInteger(spaceId) ||
      spaceId <= 0
    ) {
      this.errorMessage =
        'El ID de la cancha debe ser un número entero mayor a 0.';
      return false;
    }

    if (!this.isValidDate(startDate)) {
      this.errorMessage =
        'Ingresá una fecha de inicio válida.';
      return false;
    }

    if (!this.isValidTime(startTime)) {
      this.errorMessage =
        'Ingresá un horario válido.';
      return false;
    }

    if (![1, 2].includes(intervalWeeks)) {
      this.errorMessage =
        'La frecuencia seleccionada no es válida.';
      return false;
    }

    if (!this.isValidDate(endDate)) {
      this.errorMessage =
        'Ingresá una fecha de finalización válida.';
      return false;
    }

    if (endDate <= startDate) {
      this.errorMessage =
        'La fecha de finalización debe ser posterior a la fecha de inicio.';
      return false;
    }

    if (
      ![
        'EFECTIVO',
        'TRANSFERENCIA',
        'MERCADOPAGO'
      ].includes(paymentMethod)
    ) {
      this.errorMessage =
        'Seleccioná un método de pago válido.';
      return false;
    }

    if (
      typeof employeePin !== 'string' ||
      !employeePin.trim()
    ) {
      this.errorMessage =
        'Ingresá el PIN del empleado.';
      return false;
    }

    if (termsAccepted !== true) {
      this.errorMessage =
        'El cliente debe aceptar los términos y condiciones.';
      return false;
    }

    return true;
  }

  private isValidDate(value: unknown): boolean {
    if (
      typeof value !== 'string' ||
      !/^\d{4}-\d{2}-\d{2}$/.test(value)
    ) {
      return false;
    }

    const date = new Date(`${value}T00:00:00`);

    return !Number.isNaN(date.getTime());
  }

  private isValidTime(value: unknown): boolean {
    if (
      typeof value !== 'string' ||
      !/^\d{2}:\d{2}$/.test(value)
    ) {
      return false;
    }

    const [hours, minutes] = value
      .split(':')
      .map(Number);

    return (
      hours >= 0 &&
      hours <= 23 &&
      minutes >= 0 &&
      minutes <= 59
    );
  }

  private isValidDateTime(value: unknown): boolean {
    if (
      typeof value !== 'string' ||
      !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)
    ) {
      return false;
    }

    const [datePart, timePart] = value.split('T');

    return (
      this.isValidDate(datePart) &&
      this.isValidTime(timePart)
    );
  }

  private validateFields(
    fields: string[]
  ): boolean {
    const invalidFields: string[] = [];

    const fieldNames: Record<string, string> = {
      clientId: 'Cliente',
      spaceId: 'Cancha',
      startDatetime: 'Fecha y hora',
      startDate: 'Fecha de inicio',
      startTime: 'Horario',
      intervalWeeks: 'Frecuencia',
      endDate: 'Fecha de finalización',
      paymentMethod: 'Método de pago',
      employeePin: 'PIN del empleado',
      termsAccepted: 'Aceptación de términos'
    };

    for (const field of fields) {
      const control = this.form.get(field);

      control?.markAsTouched();
      control?.updateValueAndValidity();

      if (control?.invalid) {
        invalidFields.push(
          fieldNames[field] ?? field
        );
      }
    }

    if (invalidFields.length > 0) {
      this.errorMessage =
        `Completá correctamente: ${invalidFields.join(', ')}.`;
      return false;
    }

    return true;
  }

  backToRecurringForm(): void {
    this.previewVisible = false;
    this.previewConfirmed = false;
    this.preview = null;
    this.errorMessage = '';
  }

  getPreviewConflictCount(): number {
    return this.preview?.conflictingSlots ?? 0;
  }

  getPreviewAvailableCount(): number {
    return this.preview?.available?.length ?? 0;
  }

  getPreviewConflictDates(): string[] {
    return this.preview?.conflicts ?? [];
  }
}
