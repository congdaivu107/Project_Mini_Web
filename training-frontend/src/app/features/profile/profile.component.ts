import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { environment } from '../../../environments/environment';
import { ApiResponse } from '../../core/models/api-response.model';
import { UserProfile } from '../../core/models/user-profile.model';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProfileComponent {
  private readonly http = inject(HttpClient);
  readonly authService = inject(AuthService);

  readonly profile = signal<UserProfile | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  constructor() {
    this.loadProfile();
  }

  logout(): void {
    this.authService.logout();
  }

  private loadProfile(): void {
    this.http.get<ApiResponse<UserProfile>>(`${environment.apiBaseUrl}/profile/me`)
      .subscribe({
        next: (response) => {
          this.profile.set(response.data);
          this.loading.set(false);
        },
        error: () => {
          this.error.set('Không tải được profile.');
          this.loading.set(false);
        }
      });
  }
}

