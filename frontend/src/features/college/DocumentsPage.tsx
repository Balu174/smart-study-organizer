import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Download, FileText, Trash2, Upload } from 'lucide-react';
import {
  Button, ButtonLink, Card, EmptyState, IconButton, SelectField, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { college, collegeKeys, DOC_TYPES, type DocumentInfo } from '@/lib/api/college';
import { Crumb, Loadable, SourceBadge } from '../shared/ui';
import { formatDate, humanize } from '../shared/format';
import '../shared/pages.css';

const ACCEPT = '.pdf,.png,.jpg,.jpeg,.txt,.docx';

function sizeLabel(bytes: number) {
  return bytes < 1024 * 1024 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

function statusText(d: DocumentInfo) {
  switch (d.extractionStatus) {
    case undefined:
    case null:
      return 'Not read yet';
    case 'QUEUED':
    case 'EXTRACTING_TEXT':
    case 'AI_STRUCTURING':
      return 'Reading…';
    case 'AWAITING_CONFIRMATION':
      return 'Waiting for your check';
    default:
      return humanize(d.extractionStatus);
  }
}

function UploadCard({ documents }: { documents: DocumentInfo[] }) {
  const qc = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [docType, setDocType] = useState<string>('SYLLABUS');
  const [description, setDescription] = useState('');
  const [replaces, setReplaces] = useState('');
  const [error, setError] = useState<string | undefined>();
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    if (!file) return;
    setError(undefined);
    setBusy(true);
    try {
      await college.upload(file, docType, description || undefined, replaces || undefined);
      await qc.invalidateQueries({ queryKey: collegeKeys.documents });
      toast.success(`${file.name} uploaded`);
      setFile(null);
      setDescription('');
      setReplaces('');
      if (input.current) input.current.value = '';
    } catch (e) {
      const message = errorMessage(e);
      setError(e instanceof ApiError ? (e.fieldErrors.file ?? message) : message);
      toast.error(message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card aria-labelledby="upload-title">
      <h2 id="upload-title" className="card-title">Upload a document</h2>
      <p className="muted text-sm">PDF, PNG, JPG, TXT or DOCX, up to 20 MB. Text PDFs and TXT files can be read; you check every detail before anything is saved.</p>
      <div className="stack">
        <div className="stack-sm">
          <label className="field-label" htmlFor="doc-file">File</label>
          <input id="doc-file" ref={input} type="file" accept={ACCEPT} aria-describedby={error ? 'doc-file-error' : undefined}
            onChange={(e) => setFile(e.target.files?.[0] ?? null)} />
          {error && <p id="doc-file-error" className="field-error" role="alert">{error}</p>}
        </div>
        <div className="grid-2">
          <SelectField label="What is it?" value={docType} onChange={(e) => setDocType(e.target.value)}
            options={DOC_TYPES.map((t) => ({ value: t, label: humanize(t) }))} />
          <TextField label="Where is it from? (optional)" placeholder="e.g. College notice board, Jan 2026"
            value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>
        {documents.length > 0 && (
          <SelectField label="Is this a newer version of a document you uploaded?" value={replaces} onChange={(e) => setReplaces(e.target.value)}
            options={[{ value: '', label: 'No, it is new' }, ...documents.map((d) => ({ value: d.id, label: `${d.originalFilename} (v${d.version})` }))]} />
        )}
        <div className="row">
          <Button onClick={submit} disabled={!file} loading={busy} icon={<Upload size={18} aria-hidden="true" />}>Upload</Button>
        </div>
      </div>
    </Card>
  );
}

export default function DocumentsPage() {
  const qc = useQueryClient();
  const docs = useQuery({ queryKey: collegeKeys.documents, queryFn: college.documents });
  const remove = async (d: DocumentInfo) => {
    if (!window.confirm(`Delete ${d.originalFilename}? Details you already confirmed stay.`)) return;
    try {
      await college.deleteDocument(d.id);
      await qc.invalidateQueries({ queryKey: collegeKeys.documents });
      toast.success('Document deleted');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <header className="page-header">
        <h1>Documents</h1>
        <p>Upload your syllabus, academic calendar, marks distribution or past papers. Nothing is added until you check and confirm it.</p>
      </header>
      <Loadable query={docs}>
        {(list) => (
          <>
            <UploadCard documents={list} />
            {list.length === 0 ? (
              <EmptyState icon={<FileText aria-hidden="true" />} title="No documents yet" message="Upload your syllabus first — it fills in your subjects, units and topics." />
            ) : (
              <ul className="list" aria-label="Your documents">
                {list.map((d) => (
                  <li key={d.id} className="list-row" style={{ alignItems: 'flex-start' }}>
                    <div className="stack-sm" style={{ flex: '1 1 260px' }}>
                      <div className="item-title">{d.originalFilename}</div>
                      <div className="item-meta">
                        {humanize(d.docType)} · v{d.version} · {sizeLabel(d.sizeBytes)} · uploaded {formatDate(d.createdAt)}
                        {d.pageCount ? ` · ${d.pageCount} pages` : ''}
                      </div>
                      {d.sourceDescription && <div className="item-meta">From: {d.sourceDescription}</div>}
                      <div className="row"><SourceBadge status={d.verificationStatus} /><span className="item-meta">{statusText(d)}</span></div>
                    </div>
                    <div className="row">
                      {d.extractionStatus !== 'CONFIRMED' && (
                        <ButtonLink to={`/app/college/documents/${d.id}/review`} size="sm">
                          {d.extractionStatus === 'AWAITING_CONFIRMATION' ? 'Check details' : 'Read and check'}
                        </ButtonLink>
                      )}
                      <a className="btn btn-secondary btn-sm" href={college.downloadUrl(d.id)} download>
                        <Download size={16} aria-hidden="true" /> Download
                      </a>
                      <IconButton aria-label={`Delete ${d.originalFilename}`} onClick={() => remove(d)}><Trash2 size={18} aria-hidden="true" /></IconButton>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
      </Loadable>
    </div>
  );
}
