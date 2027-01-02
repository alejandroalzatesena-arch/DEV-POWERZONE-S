import { Component, input } from '@angular/core';

export type PzIconName =
  | 'dashboard'
  | 'routines'
  | 'progress'
  | 'library'
  | 'goals'
  | 'nutrition'
  | 'assignments'
  | 'payments'
  | 'members'
  | 'settings'
  | 'access'
  | 'attendance'
  | 'classes'
  | 'notifications'
  | 'messages'
  | 'inventory';

/** Iconos de linea del design system. Uso: `<pz-icon name="routines" />`. */
@Component({
  selector: 'pz-icon',
  template: `
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.7"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      @switch (name()) {
        @case ('dashboard') {
          <rect x="3" y="3" width="7" height="7" rx="2" />
          <rect x="14" y="3" width="7" height="7" rx="2" />
          <rect x="3" y="14" width="7" height="7" rx="2" />
          <rect x="14" y="14" width="7" height="7" rx="2" />
        }
        @case ('routines') {
          <path d="M4 9v6M7 7v10M17 7v10M20 9v6M7 12h10" />
        }
        @case ('progress') {
          <path d="M4 20V5M4 20h16" />
          <path d="M7 15l4-5 3 3 5-7" />
        }
        @case ('library') {
          <path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H19v18H6.5A2.5 2.5 0 0 1 4 18.5z" />
          <path d="M4 18.5A2.5 2.5 0 0 1 6.5 16H19" />
          <path d="M8 7h7M8 11h5" />
        }
        @case ('goals') {
          <circle cx="12" cy="12" r="8" />
          <circle cx="12" cy="12" r="4" />
          <circle cx="12" cy="12" r="1" />
        }
        @case ('nutrition') {
          <path d="M12 8c0-2 1.5-4 3.5-4 0 2-1.5 4-3.5 4Z" />
          <path d="M12 8c2.8 0 5 2.2 5 5 0 3.3-2.2 6-5 6s-5-2.7-5-6c0-2.8 2.2-5 5-5Z" />
        }
        @case ('assignments') {
          <path d="M9 5h9a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2h3" />
          <rect x="8" y="3" width="8" height="4" rx="1.4" />
          <path d="m8.5 13 2 2 4.5-4.5" />
        }
        @case ('payments') {
          <rect x="2.5" y="5.5" width="19" height="13" rx="2.5" />
          <path d="M2.5 10h19" />
          <path d="M6 15h3" />
        }
        @case ('members') {
          <circle cx="9" cy="8" r="3.2" />
          <path d="M3.5 19a5.5 5.5 0 0 1 11 0" />
          <path d="M16 5.2a3.2 3.2 0 0 1 0 5.6M17.4 19a5.5 5.5 0 0 0-2.4-4.5" />
        }
        @case ('settings') {
          <circle cx="12" cy="12" r="3" />
          <path
            d="M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06A1.7 1.7 0 0 0 15 19.4a1.7 1.7 0 0 0-1 1.55V21a2 2 0 1 1-4 0v-.09a1.7 1.7 0 0 0-1-1.55 1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.55-1H3a2 2 0 1 1 0-4h.09a1.7 1.7 0 0 0 1.55-1 1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.7 1.7 0 0 0 9 4.6a1.7 1.7 0 0 0 1-1.55V3a2 2 0 1 1 4 0v.09a1.7 1.7 0 0 0 1 1.55 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.7 1.7 0 0 0 19.4 9v.09a1.7 1.7 0 0 0 1.55 1H21a2 2 0 1 1 0 4h-.09a1.7 1.7 0 0 0-1.51.91Z"
          />
        }
        @case ('access') {
          <rect x="3" y="3" width="7" height="7" rx="1.2" />
          <rect x="14" y="3" width="7" height="7" rx="1.2" />
          <rect x="3" y="14" width="7" height="7" rx="1.2" />
          <path d="M14 14h3v3h-3zM18 18h3v3h-3zM18 14h3M14 18v3" />
        }
        @case ('attendance') {
          <path d="M16 21v-1a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v1" />
          <circle cx="9" cy="7" r="3.2" />
          <path d="M16 11l2 2 4-4" />
        }
        @case ('classes') {
          <rect x="3" y="4" width="18" height="18" rx="2" />
          <path d="M16 2v4M8 2v4M3 10h18" />
          <path d="M9 16l2 2 4-4" />
        }
        @case ('notifications') {
          <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9" />
          <path d="M10 21a2 2 0 0 0 4 0" />
        }
        @case ('messages') {
          <path d="M4 5h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H9l-5 3V7a2 2 0 0 1 2-2Z" />
          <path d="M8 10h8M8 13h5" />
        }
        @case ('inventory') {
          <path d="M3.5 7.5 12 3l8.5 4.5v9L12 21l-8.5-4.5z" />
          <path d="M3.5 7.5 12 12l8.5-4.5M12 12v9" />
        }
      }
    </svg>
  `,
  styles: [
    `
      :host {
        display: inline-flex;
        width: 1.05rem;
        height: 1.05rem;
        flex: none;
      }

      svg {
        width: 100%;
        height: 100%;
      }
    `,
  ],
})
export class PzIcon {
  readonly name = input.required<PzIconName>();
}


