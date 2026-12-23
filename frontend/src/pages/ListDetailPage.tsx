import { useState, useCallback, useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams, useNavigate } from 'react-router-dom'
import {
  DndContext,
  closestCenter,
  KeyboardSensor,
  PointerSensor,
  useSensor,
  useSensors,
  DragEndEvent,
} from '@dnd-kit/core'
import {
  arrayMove,
  SortableContext,
  sortableKeyboardCoordinates,
  verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { useList } from '../hooks/useLists'
import CheckListItemComponent from '../components/CheckListItem'
import EditableItem from '../components/EditableItem'
import NotesSection from '../components/NotesSection'
import ConfirmDialog from '../components/ConfirmDialog'
import * as api from '../services/api'
import { errorKey } from '../i18n/errors'

export default function ListDetailPage() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const {
    list,
    isLoading,
    error,
    fetchList,
    updateList,
    resetList,
    addItem,
    updateItem,
    deleteItem,
    reorderItems,
    optimisticReorder,
  } = useList(id)

  const [editMode, setEditMode] = useState(false)
  const [editingItemId, setEditingItemId] = useState<string | null>(null)
  const [newItemText, setNewItemText] = useState('')
  const [isEditingName, setIsEditingName] = useState(false)
  const [renameError, setRenameError] = useState<unknown>(null)
  const [showResetConfirm, setShowResetConfirm] = useState(false)
  const [showDeactivateConfirm, setShowDeactivateConfirm] = useState(false)
  const hasInitializedEditMode = useRef(false)
  const addItemInputRef = useRef<HTMLInputElement>(null)

  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: {
        distance: 8,
      },
    }),
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
    })
  )

  // Automatically enter edit mode for empty lists
  useEffect(() => {
    if (list && !hasInitializedEditMode.current) {
      hasInitializedEditMode.current = true
      if (list.items.length === 0) {
        setEditMode(true)
      }
    }
  }, [list])

  const handleDragEnd = useCallback(
    async (event: DragEndEvent) => {
      const { active, over } = event
      if (!over || !list || active.id === over.id) return

      const oldIndex = list.items.findIndex(item => item.id === active.id)
      const newIndex = list.items.findIndex(item => item.id === over.id)

      if (oldIndex !== -1 && newIndex !== -1) {
        const reorderedItems = arrayMove(list.items, oldIndex, newIndex)
        optimisticReorder(reorderedItems)
        const itemIds = reorderedItems.map(item => item.id)
        await reorderItems(itemIds)
      }
    },
    [list, optimisticReorder, reorderItems]
  )

  const handleAddItem = async (e: React.FormEvent) => {
    e.preventDefault()
    const description = newItemText.trim()
    if (!description) return

    await addItem(description)
    setNewItemText('')

    // Scroll the input field into view after adding an item
    setTimeout(() => {
      addItemInputRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }, 100)
  }

  const handleToggleItem = async (itemId: string, checked: boolean) => {
    await updateItem(itemId, { checked })

    // If checking an item in an inactive list, activate it automatically
    if (checked && list && !list.active && id) {
      try {
        await api.activateList(id)
        await fetchList()
      } catch (err) {
        console.error('Failed to auto-activate list:', err)
      }
    }
  }

  const handleEditItem = async (itemId: string, description: string) => {
    await updateItem(itemId, { description })
    setEditingItemId(null)
  }

  const handleDeleteItem = async (itemId: string) => {
    await deleteItem(itemId)
  }

  const handleReset = async () => {
    await resetList()
    setShowResetConfirm(false)
  }

  const handleUpdateName = async (name: string) => {
    try {
      setRenameError(null)
      await updateList({ name })
      setIsEditingName(false)
    } catch (err) {
      setRenameError(err)
    }
  }

  const handleUpdateNotes = async (notes: string) => {
    await updateList({ notes })
  }

  const handleToggleActive = async () => {
    if (!list || !id) return

    // If list is active, show confirmation before deactivating
    if (list.active) {
      setShowDeactivateConfirm(true)
      return
    }

    // If inactive, activate immediately without confirmation
    try {
      await api.activateList(id)
      await fetchList() // Refetch list data
    } catch (err) {
      console.error('Failed to activate list:', err)
    }
  }

  const handleDeactivate = async () => {
    if (!id) return
    try {
      await api.deactivateList(id)
      setShowDeactivateConfirm(false)
      await fetchList() // Refetch list data
    } catch (err) {
      console.error('Failed to deactivate list:', err)
    }
  }

  if (isLoading) {
    return (
      <div className="flex items-center justify-center min-h-[50vh]">
        <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-primary-600"></div>
      </div>
    )
  }

  if (error !== null || !list) {
    return (
      <div className="max-w-2xl mx-auto p-4">
        <div className="card p-6 text-center">
          <p className="text-red-600 dark:text-red-400 mb-4">
            {t(error !== null ? errorKey(error) : 'errors.LIST_NOT_FOUND')}
          </p>
          <button onClick={() => navigate('/')} className="btn btn-primary">
            {t('common.backToLists')}
          </button>
        </div>
      </div>
    )
  }

  const checkedCount = list.items.filter(item => item.checked).length
  const totalCount = list.items.length
  const allChecked = totalCount > 0 && checkedCount === totalCount

  return (
    <div className="max-w-2xl mx-auto p-4 pb-24">
      {/* Header */}
      <div className="flex items-center gap-3 mb-6">
        <button
          onClick={() => navigate('/')}
          className="btn-icon"
          title={t('common.backToLists')}
        >
          <svg
            className="w-6 h-6"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <line x1="19" y1="12" x2="5" y2="12" />
            <polyline points="12 19 5 12 12 5" />
          </svg>
        </button>

        {list.active && allChecked && (
          <span className="text-green-500">
            <svg
              className="w-6 h-6"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
              <polyline points="22 4 12 14.01 9 11.01" />
            </svg>
          </span>
        )}

        <div className="flex-1">
          {isEditingName ? (
            <EditableItem
              value={list.name}
              onSave={handleUpdateName}
              onCancel={() => {
                setIsEditingName(false)
                setRenameError(null)
              }}
              placeholder={t('overview.listName')}
              error={renameError !== null ? t(errorKey(renameError)) : null}
            />
          ) : (
            <button
              onClick={() => editMode && setIsEditingName(true)}
              className={`text-xl font-bold text-gray-900 dark:text-gray-100 text-left
                         ${editMode ? 'hover:text-primary-600 cursor-pointer' : 'cursor-default'}`}
            >
              {list.name}
            </button>
          )}
          <div className="text-sm text-gray-600 dark:text-gray-400">
            {totalCount === 0
              ? t('list.noItems')
              : t('list.completed', { checked: checkedCount, total: totalCount })}
          </div>
        </div>

        <button
          onClick={() => setEditMode(!editMode)}
          className={`btn-icon ${editMode ? 'bg-primary-100 dark:bg-primary-900/30 text-primary-600' : ''}`}
          title={editMode ? t('list.exitEditMode') : t('list.enterEditMode')}
        >
          <svg
            className="w-5 h-5"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" />
            <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" />
          </svg>
        </button>
      </div>

      {/* Notes Section */}
      <div className="mb-6">
        <NotesSection notes={list.notes} onSave={handleUpdateNotes} />
      </div>

      {/* Items List */}
      <div className="space-y-2 mb-6">
        <DndContext
          sensors={sensors}
          collisionDetection={closestCenter}
          onDragEnd={handleDragEnd}
        >
          <SortableContext
            items={list.items.map(item => item.id)}
            strategy={verticalListSortingStrategy}
          >
            {list.items.map(item =>
              editingItemId === item.id ? (
                <div key={item.id} className="card p-3">
                  <EditableItem
                    value={item.description}
                    onSave={description => handleEditItem(item.id, description)}
                    onCancel={() => setEditingItemId(null)}
                    placeholder={t('list.itemDescription')}
                  />
                </div>
              ) : (
                <CheckListItemComponent
                  key={item.id}
                  item={item}
                  editMode={editMode}
                  onToggle={handleToggleItem}
                  onEdit={setEditingItemId}
                  onDelete={handleDeleteItem}
                />
              )
            )}
          </SortableContext>
        </DndContext>

        {list.items.length === 0 && (
          <div className="card p-8 text-center">
            <p className="text-gray-500 dark:text-gray-400">
              {t('list.noItemsYet')}
            </p>
          </div>
        )}
      </div>

      {/* Add Item */}
      {editMode && (
        <form onSubmit={handleAddItem} className="flex gap-2 mb-6">
          <input
            ref={addItemInputRef}
            type="text"
            value={newItemText}
            onChange={e => setNewItemText(e.target.value)}
            placeholder={t('list.addItemPlaceholder')}
            className="input flex-1"
            autoFocus
          />
          <button
            type="submit"
            disabled={!newItemText.trim()}
            className="btn btn-primary"
          >
            {t('common.add')}
          </button>
        </form>
      )}

      {/* Bottom Action Bar */}
      {totalCount > 0 && (
        <div className="fixed bottom-0 left-0 right-0 bg-white dark:bg-gray-800
                        border-t border-gray-200 dark:border-gray-700 p-4">
          <div className="max-w-2xl mx-auto flex items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <button
                onClick={() => navigate('/')}
                className="btn-icon"
                title={t('common.backToLists')}
              >
                <svg
                  className="w-5 h-5"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <line x1="19" y1="12" x2="5" y2="12" />
                  <polyline points="12 19 5 12 12 5" />
                </svg>
              </button>
              {allChecked && (
                <span className="text-green-600 dark:text-green-400 flex items-center gap-1">
                  <svg
                    className="w-5 h-5"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  >
                    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                    <polyline points="22 4 12 14.01 9 11.01" />
                  </svg>
                  {t('list.allDone')}
                </span>
              )}
            </div>
            <div className="flex gap-2">
              <button
                onClick={handleToggleActive}
                className="btn btn-secondary"
              >
                {list?.active ? t('common.deactivate') : t('common.activate')}
              </button>
              <button
                onClick={() => setShowResetConfirm(true)}
                className="btn btn-secondary"
                disabled={checkedCount === 0}
              >
                {t('common.reset')}
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        isOpen={showResetConfirm}
        title={t('list.resetList')}
        message={t('list.resetMessage')}
        confirmText={t('common.reset')}
        onConfirm={handleReset}
        onCancel={() => setShowResetConfirm(false)}
      />

      <ConfirmDialog
        isOpen={showDeactivateConfirm}
        title={t('list.deactivateList')}
        message={t('list.deactivateMessage', { name: list.name })}
        confirmText={t('common.deactivate')}
        onConfirm={handleDeactivate}
        onCancel={() => setShowDeactivateConfirm(false)}
      />
    </div>
  )
}
