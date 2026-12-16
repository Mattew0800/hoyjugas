
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';

import { AccountBalanceService } from '../../../../services/AccountBalanceService/account-balance-service';
import { PendingRefundModel } from '../../models/account-balance.model';
import { InternalHeader } from '../../components/internal-header/internal-header';
import { InternalSideBar } from '../../components/internal-side-bar/internal-side-bar';

@Component({
  selector: 'app-pending-refunds-screen',
  standalone: true,
  imports: [CommonModule,
  InternalSideBar,
  InternalHeader
  ],
  templateUrl: './pending-refunds-screen.html',
  styleUrl: './pending-refunds-screen.scss'
})
export class PendingRefundsScreen implements OnInit {

  pendingRefunds: PendingRefundModel[] = [];
  loading = false;
  errorMessage = '';

  constructor(
    private accountBalanceService: AccountBalanceService
  ) {}

  ngOnInit(): void {
    this.loadPendingRefunds();
  }

  loadPendingRefunds(): void {
    this.loading = true;
    this.errorMessage = '';

    this.accountBalanceService.getPendingRefunds().subscribe({
      next: (refunds) => {
        this.pendingRefunds = refunds;
        this.loading = false;
        console.log('Devoluciones pendientes:', refunds);
      },
      error: (error) => {
        console.error('Error al cargar devoluciones pendientes:', error);
        this.errorMessage = 'No se pudieron cargar las devoluciones pendientes.';
        this.loading = false;
      }
    });
  }
}
