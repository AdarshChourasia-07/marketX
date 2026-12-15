import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/*
  A small line-icon set drawn for MarketX (24px grid, 1.8 stroke).
  Paths: "M.." are path data, "c:cx,cy,r" circles, "r:x,y,w,h,rx" rectangles.
*/
const ICONS: Record<string, string[]> = {
  home: ['M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z'],
  explore: ['c:11,11,7.5', 'M21 21l-4.6-4.6'],
  search: ['c:11,11,7.5', 'M21 21l-4.6-4.6'],
  chart: ['M3 17l6-6 4 4 8-8', 'M15 7h6v6'],
  portfolio: ['M21.2 15.9A10 10 0 1 1 8 2.8', 'M22 12A10 10 0 0 0 12 2v10z'],
  orders: ['M8 6h13', 'M8 12h13', 'M8 18h13', 'M3.5 6h.01', 'M3.5 12h.01', 'M3.5 18h.01'],
  wallet: ['r:2,5,20,15,2.5', 'M2 10h20', 'M16 15h2'],
  ipo: ['M5 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z', 'M5 22v-7'],
  bell: ['M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9', 'M13.7 21a2 2 0 0 1-3.4 0'],
  user: ['M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2', 'c:12,7,4'],
  users: ['M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2', 'c:9,7,4', 'M23 21v-2a4 4 0 0 0-3-3.9', 'M16 3.1a4 4 0 0 1 0 7.8'],
  logout: ['M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4', 'M16 17l5-5-5-5', 'M21 12H9'],
  moon: ['M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z'],
  sun: ['c:12,12,4.5', 'M12 1.5v2', 'M12 20.5v2', 'M4.6 4.6 6 6', 'M18 18l1.4 1.4', 'M1.5 12h2', 'M20.5 12h2', 'M4.6 19.4 6 18', 'M18 6l1.4-1.4'],
  plus: ['M12 5v14', 'M5 12h14'],
  minus: ['M5 12h14'],
  close: ['M18 6 6 18', 'M6 6l12 12'],
  check: ['M20 6 9 17l-5-5'],
  right: ['M9 18l6-6-6-6'],
  down: ['M6 9l6 6 6-6'],
  star: ['M12 2.5l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4l-5.9 3.1 1.2-6.5L2.5 9.4l6.6-.9z'],
  sliders: ['M4 21v-7', 'M4 10V3', 'M12 21v-9', 'M12 8V3', 'M20 21v-5', 'M20 12V3', 'M1 14h6', 'M9 8h6', 'M17 16h6'],
  shield: ['M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z', 'M9 12l2 2 4-4'],
  file: ['M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z', 'M14 2v6h6', 'M8 13h8', 'M8 17h5'],
  download: ['M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4', 'M7 10l5 5 5-5', 'M12 15V3'],
  refresh: ['M23 4v6h-6', 'M20.5 15a9 9 0 1 1-2.1-9.4L23 10'],
  building: ['M3 21h18', 'M5 21V7l7-4 7 4v14', 'M9 10h1', 'M9 14h1', 'M14 10h1', 'M14 14h1', 'M10.5 21v-3h3v3'],
  clock: ['c:12,12,9.5', 'M12 7v5l3.5 2'],
  pulse: ['M22 12h-4l-3 8L9 4l-3 8H2'],
  grid: ['r:3,3,7.5,7.5,1.5', 'r:13.5,3,7.5,7.5,1.5', 'r:3,13.5,7.5,7.5,1.5', 'r:13.5,13.5,7.5,7.5,1.5'],
  alert: ['c:12,12,9.5', 'M12 7.5v5', 'M12 16.5h.01'],
  up: ['M7 17 17 7', 'M8 7h9v9'],
  dn: ['M7 7l10 10', 'M17 8v9H8'],
  menu: ['M3 12h18', 'M3 6h18', 'M3 18h18'],
  calendar: ['r:3,4.5,18,17,2', 'M16 2.5v4', 'M8 2.5v4', 'M3 10h18'],
  lock: ['r:4,11,16,10,2', 'M8 11V7a4 4 0 0 1 8 0v4'],
  unlock: ['r:4,11,16,10,2', 'M8 11V7a4 4 0 0 1 7.8-1.2'],
  pause: ['r:6,4,4,16,1', 'r:14,4,4,16,1'],
  play: ['M6 4l14 8-14 8z'],
  trash: ['M3 6h18', 'M8 6V4h8v2', 'M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6'],
  more: ['c:5,12,1', 'c:12,12,1', 'c:19,12,1'],
};

interface Shape { kind: 'path' | 'circle' | 'rect'; d?: string; n?: number[]; }

@Component({
  selector: 'mx-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg [attr.width]="size()" [attr.height]="size()" viewBox="0 0 24 24" fill="none" stroke="currentColor"
         stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      @for (s of shapes(); track $index) {
        @switch (s.kind) {
          @case ('circle') { <circle [attr.cx]="s.n![0]" [attr.cy]="s.n![1]" [attr.r]="s.n![2]" /> }
          @case ('rect') { <rect [attr.x]="s.n![0]" [attr.y]="s.n![1]" [attr.width]="s.n![2]" [attr.height]="s.n![3]" [attr.rx]="s.n![4]" /> }
          @default { <path [attr.d]="s.d" /> }
        }
      }
    </svg>`,
  styles: [':host { display: inline-flex; flex: none; } svg { display: block; }'],
})
export class Icon {
  readonly name = input.required<string>();
  readonly size = input(20);
  protected readonly shapes = computed<Shape[]>(() =>
    (ICONS[this.name()] ?? ICONS['alert']).map((s) => {
      if (s.startsWith('c:')) return { kind: 'circle', n: s.slice(2).split(',').map(Number) };
      if (s.startsWith('r:')) return { kind: 'rect', n: s.slice(2).split(',').map(Number) };
      return { kind: 'path', d: s };
    }),
  );
}
