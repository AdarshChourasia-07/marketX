import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Api } from '../../core/api';
import { JobRun, ReportFile } from '../../core/models';
import { Notify } from '../../core/notify.service';
import { Status } from '../../shared/bits';
import { Icon } from '../../shared/icon';

type Folder = 'bhavcopy' | 'ipo' | 'failed';

@Component({
  selector: 'mx-admin-reports',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, Status, Icon],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>Reports and batch jobs</h1>
        <p>Apache Camel routes in the integration service write these files. Drop a companies CSV into <code>runtime/files/inbox/companies</code> to bulk-add companies.</p></div>
        <div class="rerun"><input #d type="date" [value]="today" /><button class="chip on" (click)="rerun(d.value)">Re-run end of day</button></div></div>

      <section class="panel">
        <div class="panel-head"><h2>Job runs</h2><button class="chip" (click)="load()"><mx-icon name="refresh" [size]="16" /> Refresh</button></div>
        <div class="table-wrap"><table class="grid">
          <thead><tr><th>Job</th><th>Run key</th><th>Status</th><th class="r">Records in</th><th class="r">Out</th><th class="r">Errors</th><th>Started</th><th>Took</th></tr></thead>
          <tbody>
            @for (j of jobs(); track j.id) {
              <tr><td><b>{{ j.jobName }}</b></td><td class="muted">{{ j.runKey }}</td><td><mx-status [value]="j.status" /></td>
                <td class="r">{{ j.recordsIn }}</td><td class="r">{{ j.recordsOut }}</td>
                <td class="r" [title]="j.errorDetail ?? ''" [class.loss]="j.errorCount > 0">{{ j.errorCount }}</td>
                <td class="muted">{{ j.startedAt | date:'d MMM, HH:mm:ss' }}</td><td class="muted">{{ took(j) }}</td></tr>
            } @empty { <tr><td colspan="8" class="empty">No runs yet. Use Market control, Run end of day.</td></tr> }
          </tbody></table></div>
      </section>

      <section class="panel files">
        <div class="panel-head"><h2>Files</h2>
          <div class="seg">@for (f of folders; track f.v) { <button [class.on]="folder() === f.v" (click)="openFolder(f.v)">{{ f.l }}</button> }</div></div>
        <table class="grid"><tbody>
          @for (f of files(); track f.name) {
            <tr><td><mx-icon name="file" [size]="16" /> {{ f.name }}</td><td class="r muted">{{ f.sizeBytes / 1024 | number:'1.0-1' }} KB</td>
              <td class="muted">{{ f.modifiedAt | date:'d MMM, HH:mm' }}</td>
              <td class="r"><button class="chip" (click)="download(f)"><mx-icon name="download" [size]="16" /> Download</button></td></tr>
          } @empty { <tr><td class="muted">No files in this folder.</td></tr> }
        </tbody></table>
      </section>
    </div>`,
  styles: [`
    code { background: var(--mx-raised); padding: 1px 6px; border-radius: 5px; font-size: 13px; }
    .rerun { display: flex; gap: 8px; } .rerun input { font: inherit; padding: 6px 10px; border-radius: 8px; border: 1px solid var(--mx-line-strong); background: var(--mx-surface); color: var(--mx-ink); }
    .files { margin-top: 20px; }
  `],
})
export class AdminReports implements OnInit {
  private api = inject(Api);
  private notify = inject(Notify);
  protected readonly today = new Date().toISOString().slice(0, 10);
  protected readonly folders: { v: Folder; l: string }[] = [{ v: 'bhavcopy', l: 'Bhavcopy' }, { v: 'ipo', l: 'IPO allotment' }, { v: 'failed', l: 'Rejected uploads' }];
  protected readonly folder = signal<Folder>('bhavcopy');
  protected readonly jobs = signal<JobRun[]>([]);
  protected readonly files = signal<ReportFile[]>([]);

  ngOnInit() { this.load(); }
  protected load() {
    this.api.jobs().subscribe((p) => this.jobs.set(p.content));
    this.openFolder(this.folder());
  }
  protected openFolder(f: Folder) { this.folder.set(f); this.api.reportFiles(f).subscribe((l) => this.files.set(l)); }
  protected download(f: ReportFile) {
    this.api.download(`/admin/reports/files/${this.folder()}/${encodeURIComponent(f.name)}`, f.name).subscribe({ error: (e) => this.notify.error(e) });
  }
  protected rerun(date: string) {
    this.api.rerunEod(date).subscribe({ next: () => { this.notify.ok('End-of-day job started'); setTimeout(() => this.load(), 3000); }, error: (e) => this.notify.error(e) });
  }
  protected took(j: JobRun) {
    if (!j.finishedAt) return '';
    const ms = new Date(j.finishedAt).getTime() - new Date(j.startedAt).getTime();
    return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
  }
}
