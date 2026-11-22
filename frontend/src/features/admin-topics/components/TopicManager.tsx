import { useRef } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'
import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import type { TopicAdminItem } from '../model/topic'
import type { TopicPanel } from '../model/topicManagerState'
import { useTopicList, type TopicListLoad } from '../useTopicList'
import { useTopicManager } from '../useTopicManager'
import { TopicForm } from './TopicForm'
import { TopicList } from './TopicList'
import { TopicMessages } from './TopicMessages'

const CREATE_TITLE = 'Topic mới'
const EDIT_TITLE = 'Sửa Topic'

/** Topic Management screen: the catalog of Topics. */
export function TopicManager() {
  const { load, reload } = useTopicList()
  const manager = useTopicManager(reload)
  const { state, dirty } = manager
  const firstFieldRef = useRef<HTMLInputElement>(null)
  // Typed text is never dropped silently: while a form has unsaved changes or
  // an action is running, no other form can be opened. "Hủy" is the way out.
  const locked = dirty || state.pending !== null
  const panel = state.panel
  const messages = <TopicMessages failure={state.failure} notice={state.notice} />

  return (
    <section className="topic-manager">
      <header className="admin-page-header">
        <h1>Topic</h1>
        <button type="button" className="admin-button admin-button-primary" disabled={locked} onClick={manager.openCreate}>
          Tạo Topic
        </button>
      </header>
      <p className="admin-page-intro">
        Topic là cách tổ chức nội dung công khai. Topic đã tắt không nhận thêm bài mới, nhưng các bài đã gắn vẫn được giữ.
      </p>
      {panel.mode === 'closed' && messages}
      <TopicListSection load={load} onRetry={reload} onEdit={manager.openEdit} editDisabled={locked} />
      {panel.mode !== 'closed' && (
        <AdminDialog
          title={dialogTitleOf(panel)}
          size="medium"
          onClose={manager.close}
          closeDisabled={state.pending !== null}
          initialFocus={firstFieldRef}
        >
          {messages}
          <TopicForm
            key={panel.mode === 'edit' ? panel.topic.id : 'create'}
            topic={panel.mode === 'edit' ? panel.topic : null}
            fields={state.fields}
            failure={state.failure}
            pending={state.pending}
            dirty={dirty}
            firstFieldRef={firstFieldRef}
            onChange={manager.changeFields}
            onSubmit={() => void manager.save()}
            onCancel={manager.close}
            onDelete={() => void manager.remove()}
          />
        </AdminDialog>
      )}
    </section>
  )
}

function dialogTitleOf(panel: Exclude<TopicPanel, { mode: 'closed' }>): string {
  return panel.mode === 'edit' ? EDIT_TITLE : CREATE_TITLE
}

interface TopicListSectionProps {
  load: TopicListLoad
  onRetry: () => void
  onEdit: (topic: TopicAdminItem) => void
  editDisabled: boolean
}

function TopicListSection({ load, onRetry, onEdit, editDisabled }: TopicListSectionProps) {
  switch (load.status) {
    case 'loading':
      return <AdminStateBlock kind="loading" text="Đang tải danh sách Topic…" />
    case 'failed':
      return (
        <AdminStateBlock
          kind="error"
          text="Không tải được danh sách Topic do lỗi kết nối hoặc máy chủ."
          onRetry={onRetry}
        />
      )
    case 'ready':
      return <TopicList topics={load.topics} editDisabled={editDisabled} onEdit={onEdit} />
  }
}
