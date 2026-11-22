import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router'

import { ModuleEditor } from '../../features/admin-learning/components/ModuleEditor'
import { moduleEditorPath } from '../../features/admin-learning/learningRoutes'
import type { LearningNotice } from '../../features/admin-learning/model/learningEditorState'
import { blankModuleFields } from '../../features/admin-learning/model/module'
import { useLeaveToIndex } from '../../features/admin-content/useLeaveToIndex'
import { useAdminModule } from '../../features/admin-learning/useAdminModule'
import { useNewModuleParent } from '../../features/admin-learning/useNewModuleParent'
import { AdminNotFoundPage } from './AdminNotFoundPage'
import { AdminStateBlock } from '../../shared/ui/AdminStateBlock'

export function ModuleEditorPage() {
  const { moduleId } = useParams()
  const location = useLocation()

  if (moduleId === undefined) {
    return <NewModuleEditor />
  }
  return <ExistingModuleEditor key={moduleId} moduleId={moduleId} initialNotice={noticeFrom(location.state)} />
}

function NewModuleEditor() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const parent = useNewModuleParent(searchParams.get('seriesId'))

  if (parent.status === 'loading') {
    return <AdminStateBlock kind="loading" text="Đang tải Series…" />
  }
  return (
    <ModuleEditor
      initial={null}
      initialNotice={null}
      blank={blankModuleFields(parent.parent)}
      onCreated={(id) => {
        // Replace the create URL, so Back does not reopen an empty form and refresh does not create a second Module.
        void navigate(moduleEditorPath(id), { replace: true, state: { notice: 'created' } })
      }}
    />
  )
}

function ExistingModuleEditor({ moduleId, initialNotice }: { moduleId: string; initialNotice: LearningNotice | null }) {
  const { load, retry } = useAdminModule(moduleId)
  const leaveToIndex = useLeaveToIndex()

  switch (load.status) {
    case 'loading':
      return <AdminStateBlock kind="loading" text="Đang tải Module…" />
    case 'not-found':
      return <AdminNotFoundPage />
    case 'failed':
      return (
        <AdminStateBlock kind="error" text="Không tải được Module do lỗi kết nối hoặc máy chủ." onRetry={retry} />
      )
    case 'ready':
      return <ModuleEditor initial={load.module} initialNotice={initialNotice} onRemoved={leaveToIndex} />
  }
}

function noticeFrom(state: unknown): LearningNotice | null {
  return typeof state === 'object' && state !== null && 'notice' in state && state.notice === 'created'
    ? 'created'
    : null
}
