import { useRef } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'
import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import type { ConceptAdminItem } from '../model/concept'
import type { ConceptPanel } from '../model/conceptManagerState'
import { useConceptList, type ConceptListLoad } from '../useConceptList'
import { useConceptManager } from '../useConceptManager'
import { ConceptForm } from './ConceptForm'
import { ConceptList } from './ConceptList'
import { ConceptMessages } from './ConceptMessages'

const CREATE_TITLE = 'Concept mới'
const EDIT_TITLE = 'Sửa Concept'

/** Concept Management screen: the retrieval vocabulary. */
export function ConceptManager() {
  const { load, reload } = useConceptList()
  const manager = useConceptManager(reload)
  const { state, dirty } = manager
  const firstFieldRef = useRef<HTMLInputElement>(null)
  // Typed text is never dropped silently: while a form has unsaved changes or
  // an action is running, no other form can be opened. Cancel is the way out.
  const locked = dirty || state.pending !== null
  const panel = state.panel
  const messages = <ConceptMessages failure={state.failure} notice={state.notice} />

  return (
    <section className="concept-manager">
      <header className="admin-page-header">
        <h1>Concept</h1>
        <button type="button" className="admin-button admin-button-primary" disabled={locked} onClick={manager.openCreate}>
          Tạo Concept
        </button>
      </header>
      <p className="admin-page-intro">
        Concept là từ vựng truy hồi, không phải Topic: mỗi Concept gom các cách nói của cùng một ý để Search hiểu chúng.
        Concept không có trang công khai.
      </p>
      {panel.mode === 'closed' && messages}
      <ConceptListSection load={load} onRetry={reload} onEdit={manager.openEdit} editDisabled={locked} />
      {panel.mode !== 'closed' && (
        <AdminDialog
          title={dialogTitleOf(panel)}
          size="large"
          onClose={manager.close}
          closeDisabled={state.pending !== null}
          initialFocus={firstFieldRef}
        >
          {messages}
          <ConceptForm
            key={panel.mode === 'edit' ? panel.concept.id : 'create'}
            concept={panel.mode === 'edit' ? panel.concept : null}
            fields={state.fields}
            failure={state.failure}
            pending={state.pending}
            dirty={dirty}
            firstFieldRef={firstFieldRef}
            onChange={manager.changeFields}
            onAddExpression={manager.addExpression}
            onChangeExpression={manager.changeExpression}
            onRemoveExpression={manager.removeExpression}
            onSubmit={() => void manager.save()}
            onCancel={manager.close}
            onDelete={() => void manager.remove()}
          />
        </AdminDialog>
      )}
    </section>
  )
}

function dialogTitleOf(panel: Exclude<ConceptPanel, { mode: 'closed' }>): string {
  return panel.mode === 'edit' ? EDIT_TITLE : CREATE_TITLE
}

interface ConceptListSectionProps {
  load: ConceptListLoad
  onRetry: () => void
  onEdit: (concept: ConceptAdminItem) => void
  editDisabled: boolean
}

function ConceptListSection({ load, onRetry, onEdit, editDisabled }: ConceptListSectionProps) {
  switch (load.status) {
    case 'loading':
      return <AdminStateBlock kind="loading" text="Đang tải danh sách Concept…" />
    case 'failed':
      return (
        <AdminStateBlock
          kind="error"
          text="Không tải được danh sách Concept do lỗi kết nối hoặc máy chủ."
          onRetry={onRetry}
        />
      )
    case 'ready':
      return <ConceptList concepts={load.concepts} editDisabled={editDisabled} onEdit={onEdit} />
  }
}
