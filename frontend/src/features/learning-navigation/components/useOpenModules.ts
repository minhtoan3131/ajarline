import { useState } from 'react'

import type { SeriesModuleItem } from '../model/publicSeries'

/**
 * Which Modules of a Series show their Articles. The first one starts open.
 * The route and the map beside the overview share this, so a map link can open
 * the Module it goes to.
 */
export function useOpenModules(modules: SeriesModuleItem[]) {
  const [openIds, setOpenIds] = useState<ReadonlySet<string>>(
    () => new Set(modules.slice(0, 1).map((item) => item.id)),
  )

  return {
    openIds,
    allOpen: openIds.size === modules.length,
    toggle(id: string) {
      setOpenIds((current) => {
        // A new Set each time, so React sees the change.
        const next = new Set(current)
        if (!next.delete(id)) {
          next.add(id)
        }
        return next
      })
    },
    open(id: string) {
      setOpenIds((current) => new Set(current).add(id))
    },
    setAll(open: boolean) {
      setOpenIds(open ? new Set(modules.map((item) => item.id)) : new Set())
    },
  }
}

export type OpenModules = ReturnType<typeof useOpenModules>
