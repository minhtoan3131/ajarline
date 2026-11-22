import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import type { ConceptAdminItem } from '../model/concept'
import { useConceptList, type ConceptListLoad } from '../useConceptList'
import { useConceptManager } from '../useConceptManager'
import { ConceptForm } from './ConceptForm'
import { ConceptList } from './ConceptList'
import { ConceptMessages } from './ConceptMessages'

/** Concept Management screen: the retrieval vocabulary. */
export function ConceptManager() {
  const { load, reload } = useConceptList()
  const manager = useConceptManager(reload)
  const { state, dirty } = manager
  // Typed text is never dropped silently: while a form has unsaved changes or
  // an action is running, no other form can be opened. Cancel is the way out.
  const locked = dirty || state.pending !== null

  return (
    <section className="concept-manager">
      <div className="concept-manager-bar">
        <h1>Concept</h1>
        <button type="button" className="admin-button admin-button-primary" disabled={locked} onClick={manager.openCreate}>
          Tạo Concept
        </button>
      </div>
      <p className="admin-field-hint">
        Concept là từ vựng truy hồi, không phải Topic: mỗi Concept gom các cách nói của cùng một ý để Search hiểu chúng.
        Concept không có trang công khai.
      </p>
      {dirty && <p className="admin-field-hint">Lưu hoặc hủy thay đổi hiện tại trước khi mở Concept khác.</p>}
      <ConceptMessages failure={state.failure} notice={state.notice} />
      {state.panel.mode !== 'closed' && (
        <ConceptForm
          key={state.panel.mode === 'edit' ? state.panel.concept.id : 'create'}
          concept={state.panel.mode === 'edit' ? state.panel.concept : null}
          fields={state.fields}
          failure={state.failure}
          pending={state.pending}
          dirty={dirty}
          onChange={manager.changeFields}
          onAddExpression={manager.addExpression}
          onChangeExpression={manager.changeExpression}
          onRemoveExpression={manager.removeExpression}
          onSubmit={() => void manager.save()}
          onCancel={manager.close}
          onDelete={() => void manager.remove()}
        />
      )}
      <ConceptListSection load={load} onRetry={reload} onEdit={manager.openEdit} editDisabled={locked} />
    </section>
  )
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
