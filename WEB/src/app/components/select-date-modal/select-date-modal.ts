import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';

interface CalendarDay {
  day: number | null;
  hasSlots: boolean;
}

const MONTH_NAMES = [
  'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
  'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'
];

@Component({
  selector: 'app-select-date-modal',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './select-date-modal.html',
  styleUrl: './select-date-modal.scss',
})
export class SelectDateModal {

  @Input() isClosing = false;
  @Input() availableDates: string[] = [];
  @Input() initialDate: string | null = null;
  @Output() onClose   = new EventEmitter<void>();
  @Output() onConfirm = new EventEmitter<string>();

  // ── Estado del calendario ─────────────────────────────────────────
  private today = new Date();
  currentYear  = this.today.getFullYear();
  currentMonth = this.today.getMonth();

  selectedDay: number | null = null;

  ngOnInit(): void {
    if (!this.initialDate) return;
    const [year, month, day] = this.initialDate.split('-').map(Number);
    if (!year || !month || !day) return;
    this.currentYear = year;
    this.currentMonth = month - 1;
    this.selectedDay = day;
  }

  get monthLabel(): string {
    return `${MONTH_NAMES[this.currentMonth]} ${this.currentYear}`;
  }

  get calendarDays(): CalendarDay[] {
    const firstWeekday = new Date(this.currentYear, this.currentMonth, 1).getDay();

    const offset = (firstWeekday === 0 ? 6 : firstWeekday - 1);

    const daysInMonth = new Date(this.currentYear, this.currentMonth + 1, 0).getDate();

    const cells: CalendarDay[] = [];

    for (let i = 0; i < offset; i++) {
      cells.push({ day: null, hasSlots: false });
    }

    for (let d = 1; d <= daysInMonth; d++) {
      cells.push({ day: d, hasSlots: this.hasSlots(d) });
    }

    return cells;
  }

  isPast(day: number): boolean {
    const cellDate = new Date(this.currentYear, this.currentMonth, day);
    const todayMidnight = new Date(this.today.getFullYear(), this.today.getMonth(), this.today.getDate());
    return cellDate < todayMidnight;
  }

  hasSlots(day: number): boolean {
    const key = `${this.currentYear}-${(this.currentMonth + 1).toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}`;
    return this.availableDates.includes(key);
  }

  isSelected(day: number): boolean {
    return this.selectedDay === day;
  }

  // ── Interacción ───────────────────────────────────────────────────
  selectDay(day: number | null): void {
    if (day === null || this.isPast(day) || !this.hasSlots(day)) return;
    this.selectedDay = day;
  }

  prevMonth(): void {
    if (this.currentMonth === 0) {
      this.currentMonth = 11;
      this.currentYear--;
    } else {
      this.currentMonth--;
    }
  }

  nextMonth(): void {
    if (this.currentMonth === 11) {
      this.currentMonth = 0;
      this.currentYear++;
    } else {
      this.currentMonth++;
    }
  }

  // ── Emisión ───────────────────────────────────────────────────────
  close(): void {
    this.onClose.emit();
  }

  confirm(): void {
    if (!this.selectedDay || !this.hasSlots(this.selectedDay) || this.isPast(this.selectedDay)) return;
    const label = `${this.selectedDay} de ${MONTH_NAMES[this.currentMonth]} ${this.currentYear}`;
    this.onConfirm.emit(label);
    this.close();
  }
}
