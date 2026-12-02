import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Entry, MACHINES } from '../entry.model';
import { EntryService } from '../entry.service';

@Component({
  selector: 'app-entries',
  templateUrl: './entries.component.html',
  styleUrls: ['./entries.component.css']
})
export class EntriesComponent implements OnInit {
  machines = MACHINES;
  entries: Entry[] = [];
  loading = false;
  errorMessage = '';
  successMessage = '';
  formOpen = false;
  editing: Entry | null = null;

  filterForm: FormGroup;
  entryForm: FormGroup;

  constructor(private fb: FormBuilder, private api: EntryService) {
    this.filterForm = this.fb.group({
      machineId: [MACHINES[0], Validators.required],
      date: [this.today(), Validators.required]
    });
    this.entryForm = this.fb.group({
      hour: [null, [Validators.required, Validators.min(0), Validators.max(23)]],
      producedQty: [null, [Validators.required, Validators.min(0)]],
      rejectedQty: [null, [Validators.required, Validators.min(0)]]
    });
  }

  ngOnInit(): void {
    this.load();
  }

  private today(): string {
    const d = new Date();
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    return `${d.getFullYear()}-${mm}-${dd}`;
  }

  get machineId(): string { return this.filterForm.value.machineId; }
  get date(): string { return this.filterForm.value.date; }

  get totalProduced(): number { return this.entries.reduce((s, e) => s + e.producedQty, 0); }
  get totalRejected(): number { return this.entries.reduce((s, e) => s + e.rejectedQty, 0); }

  load(): void {
    this.clearMessages();
    if (this.filterForm.invalid) { return; }
    this.loading = true;
    this.api.list(this.machineId, this.date).subscribe(
      entries => { this.entries = entries; this.loading = false; },
      err => { this.entries = []; this.loading = false; this.showError(err); }
    );
  }

  openAdd(): void {
    this.clearMessages();
    this.editing = null;
    this.entryForm.reset();
    this.entryForm.get('hour')!.enable();
    this.formOpen = true;
  }

  openEdit(entry: Entry): void {
    this.clearMessages();
    this.editing = entry;
    this.entryForm.reset({
      hour: entry.hour, producedQty: entry.producedQty, rejectedQty: entry.rejectedQty
    });
    this.entryForm.get('hour')!.disable();   // hour is part of the key, so it cannot change
    this.formOpen = true;
  }

  cancel(): void {
    this.formOpen = false;
    this.editing = null;
  }

  save(): void {
    this.clearMessages();
    if (this.entryForm.invalid) { this.entryForm.markAllAsTouched(); return; }
    const v = this.entryForm.getRawValue();

    if (this.editing) {
      this.api.update(this.editing.entryId!, v.producedQty, v.rejectedQty).subscribe(
        () => this.afterSave('Entry updated.'),
        err => this.showError(err)
      );
    } else {
      const entry: Entry = {
        machineId: this.machineId, shiftDate: this.date,
        hour: v.hour, producedQty: v.producedQty, rejectedQty: v.rejectedQty
      };
      this.api.create(entry).subscribe(
        () => this.afterSave('Entry added.'),
        err => this.showError(err)
      );
    }
  }

  remove(entry: Entry): void {
    this.clearMessages();
    if (!confirm(`Delete the entry for hour ${entry.hour} on ${entry.machineId}?`)) { return; }
    this.api.delete(entry.entryId!).subscribe(
      () => { this.successMessage = 'Entry deleted.'; this.reloadList(); },
      err => this.showError(err)
    );
  }

  private afterSave(message: string): void {
    this.cancel();
    this.api.list(this.machineId, this.date).subscribe(e => { this.entries = e; this.successMessage = message; });
  }

  private reloadList(): void {
    this.api.list(this.machineId, this.date).subscribe(e => this.entries = e, err => this.showError(err));
  }

  private showError(err: any): void {
    if (err && err.error && err.error.message) {
      this.errorMessage = err.error.message;          // message sent by the backend
    } else if (err && err.status === 0) {
      this.errorMessage = 'Cannot reach the server. Check that the API is running on port 8080.';
    } else {
      this.errorMessage = 'Something went wrong. Please try again.';
    }
  }

  private clearMessages(): void {
    this.errorMessage = '';
    this.successMessage = '';
  }
}
