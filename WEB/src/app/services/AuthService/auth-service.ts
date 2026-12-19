import { Injectable } from '@angular/core';
import {HttpClient} from '@angular/common/http';
import {User} from '../../models/User';
import {RegisterRequestDTO} from '../../models/RegisterRequestDTO';
import {LoginRequestDTO} from '../../models/LoginRequestDTO';
import {BehaviorSubject, catchError, Observable, of, tap} from 'rxjs';
import {LoginResponseDTO} from '../../models/LoginResponseDTO';
import {getAuthApiUrl, getUserApiUrl} from '../../config/api.config';
import {AdminCreatedModel} from '../../screens/internal/models/admin-created.model';

@Injectable({
  providedIn: 'root',
})
export class AuthService {

  API_URL = getAuthApiUrl();
  USER_API_URL=getUserApiUrl();

  private currentUserSubject = new BehaviorSubject<User | null>(null);
  public currentUser$ = this.currentUserSubject.asObservable();


  constructor(public http: HttpClient) {
  this.checkBackendSession().subscribe();
  }

  checkBackendSession(): Observable<User | null> {
    return this.http.get<User>(`${this.USER_API_URL}/me`, { withCredentials: true }).pipe(
      tap(user => this.currentUserSubject.next(user)),
      catchError(() => {
        this.currentUserSubject.next(null);
        return of(null);
      })
    );
  }

  logUser(user: LoginRequestDTO): Observable<LoginResponseDTO> {
    return this.http.post<LoginResponseDTO>(`${this.API_URL}/login`, user, { withCredentials: true }).pipe(
      tap(() => {
        this.checkBackendSession().subscribe();
      })
    );
  }



  setCurrentUser(user: User): void {
    this.currentUserSubject.next(user);
  }

  get currentUserValue(): User | null {
    return this.currentUserSubject.value;
  }

  private clearCurrentUser(): void {
    this.currentUserSubject.next(null);
  }

  registerUser(user: RegisterRequestDTO){
    return this.http.post<RegisterRequestDTO>(`${this.API_URL}/register`,user);
  }

  forgotPassword(email: string): Observable<string> {
    return this.http.post(
      `${this.API_URL}/forgot-password`,
      { email },
      { responseType: 'text' }
    );
  }

  resetPassword(token: string, newPassword: string): Observable<string> {
    return this.http.post(
      `${this.API_URL}/reset-password`,
      { token, newPassword },
      { responseType: 'text' }
    );
  }

  registerAdmin(admin: RegisterRequestDTO) {
    return this.http.post<AdminCreatedModel>(
      `${this.API_URL}/register-admin`,
      admin,
      { withCredentials: true }
    );
  }

  logout(): Observable<any> {
    return this.http.post(
      `${this.API_URL}/logout`,
      {},
      {
        withCredentials: true,
        responseType: 'text'
      }
    ).pipe(
      tap(() => {
        this.clearCurrentUser();
      })
    );
  }



}
