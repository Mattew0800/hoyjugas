import { Routes } from '@angular/router';
import {LogIn} from './screens/log-in/log-in';
import {Onboarding} from './screens/onboarding/onboarding';
import {SignUp} from './screens/sign-up/sign-up';
import {ForgotPasswordComponent} from './screens/forgot-password/forgot-password.component';
import {ResetPasswordComponent} from './screens/reset-password/reset-password.component';
import {Error} from './screens/error/error';
import {SplashComponent} from './screens/splash/splash';
import {Home} from './screens/home/home';
import {Booking} from './screens/booking/booking';
import {FieldSchedule} from './screens/field-schedule/field-schedule';
import {BookingConfirmation} from './screens/booking-confirmation/booking-confirmation';
import {Profile} from './screens/profile/profile';
import {ChangePassword} from './screens/password/password';
import {HistoryBookings} from './screens/history-bookings/history-bookings';
import {Dashboard} from './screens/internal/dashboard/dashboard';
import {SpacesScreen} from './screens/internal/Spaces/spaces-screen/spaces-screen';
import {InternalLogin} from './screens/internal/internal-login/internal-login';
import {EmployeesScreen} from './screens/internal/Employees/employees-screen/employees-screen';
import {authGuard} from './auth/AuthGuard';
import {guestGuard} from './auth/GuestGuard';
import { StepTimeSelection } from './screens/step-time-selection/step-time-selection';
import {StepPaymentSelection} from './screens/step-payment-selection/step-payment-selection';
import {BookingSuccess} from './screens/booking-success/booking-success';
import {internalAuthGuard} from './auth/InternalAuthGuard';
import {Contact} from './screens/contact/contact';
import {CustomersScreen} from './screens/internal/Customers/customers-screen/customers-screen';
import {SystemConfigScreen} from './screens/internal/SystemConfig/system-config/system-config';
import {BookingDetailsComponent} from './screens/booking-details/booking-details.component';
import { ProductsScreen } from './screens/internal/Products/products-screen/products-screen';
import {CategoriesScreen} from'./screens/internal/Categories/categories-screen/categories-screen';
import {SuppliersScreen} from'./screens/internal/Suppliers/suppliers-screen/suppliers-screen';
import { InventoryScreen } from './screens/internal/Inventory/inventory-screen/inventory-screen';
import { SalesScreen } from './screens/internal/Sales/sales-screen/sales-screen';
import { ExpensesScreen } from './screens/internal/Expenses/expenses-screen/expenses-screen';
import {CashScreen} from './screens/internal/Cash/cash-screen/cash-screen';
import {ReportsScreen} from './screens/internal/Reports/reports-screen/reports-screen';
import {AccountBalanceScreen} from './screens/internal/AccountBalance/account-balance-screen/account-balance-screen';
import {PendingRefundsScreen} from './screens/internal/PendingRefunds/pending-refunds-screen/pending-refunds-screen';
import {TermsComponent} from './screens/terms/terms.component';
import {HolidaysModeComponent} from './screens/holidays-mode/holidays-mode.component';

export const routes: Routes = [
  {path:'', component:SplashComponent},
  {path:'onboarding', component:Onboarding,canActivate: [guestGuard]},
  {path:'sign-in', component:LogIn,canActivate: [guestGuard]},
  {path:'sign-up', component:SignUp,canActivate: [guestGuard]},
  {path:'forgot-password', component:ForgotPasswordComponent, canActivate: [guestGuard]},
  {path:'reset-password', component:ResetPasswordComponent, canActivate: [guestGuard]},
  {path:'home', component: Home, canActivate: [authGuard]},
  {path:'booking', component: Booking, canActivate: [authGuard]},
  {path:'field-schedule/date-selection', component: FieldSchedule, canActivate: [authGuard]},
  {path:'field-schedule/time-selection', component: StepTimeSelection, canActivate: [authGuard]},
  {path:'field-schedule/payment-selection', component: StepPaymentSelection, canActivate: [authGuard]},
  {path:'booking-confirmation', component: BookingConfirmation, canActivate:[authGuard]},
  {path:'booking-success', component: BookingSuccess},
  {path:'profile', component:Profile, canActivate:[authGuard]},
  {path:'change-password', component:ChangePassword, canActivate:[authGuard]},
  {path:'my-bookings', component:HistoryBookings, canActivate:[authGuard]},
  {path:'booking-details', component:BookingDetailsComponent, canActivate:[authGuard]},

  {path:'contact', component: Contact, canActivate: [authGuard]},
  {path:'terms', component: TermsComponent, canActivate: [guestGuard]},

  {path:'internal/spaces',component: SpacesScreen, canActivate:[internalAuthGuard], data: { roles: ['ADMIN'] }},
  {path:'internal/employees', component:EmployeesScreen, canActivate:[internalAuthGuard], data: { roles: ['ADMIN'] }},
  {path:'internal/customers', component:CustomersScreen, canActivate:[internalAuthGuard]},
  {path:'internal/config', component:SystemConfigScreen, canActivate:[internalAuthGuard], data: { roles: ['ADMIN']}},
  {path: 'internal/products', component: ProductsScreen, canActivate: [internalAuthGuard], data: { roles: ['ADMIN'] }},
  {path: 'internal/categories', component: CategoriesScreen,canActivate: [internalAuthGuard], data: {roles:['ADMIN']}},
  {path: 'internal/suppliers', component: SuppliersScreen,canActivate: [internalAuthGuard], data: {roles:['ADMIN']}},
  {path: 'internal/inventory', component: InventoryScreen,canActivate:[internalAuthGuard]},
  {path:'internal/sales', component:SalesScreen,canActivate:[internalAuthGuard]},
  {path:'internal/expenses', component:ExpensesScreen,canActivate:[internalAuthGuard]},
  {path:'internal/cash', component:CashScreen, canActivate:[internalAuthGuard], data:{roles: ['ADMIN']}},
  {path:'internal/reports', component:ReportsScreen, canActivate:[internalAuthGuard], data:{roles: ['ADMIN']}},
  {path:'internal/account-balance', component:AccountBalanceScreen, canActivate:[internalAuthGuard]},
  {path:'internal/pending-refunds', component:PendingRefundsScreen, canActivate:[internalAuthGuard]},
  {path:'internal/expenses', component:ExpensesScreen,canActivate:[internalAuthGuard],data:{roles: ['ADMIN']}},
  {path:'internal/login', component:InternalLogin},
  {path:'internal/dashboard', component: Dashboard, canActivate:[internalAuthGuard]},
  {path:'internal/spaces',component: SpacesScreen, canActivate:[internalAuthGuard]},
  {path:'internal/employees', component:EmployeesScreen, canActivate:[internalAuthGuard]},
  {path:'**', component: Error}

];
