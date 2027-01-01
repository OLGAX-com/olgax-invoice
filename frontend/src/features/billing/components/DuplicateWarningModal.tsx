import { Button, Callout, Dialog, Feedback } from '../../../components/ui'

interface DuplicateWarningModalProps {
  open: boolean
  matchingInvoiceNumber: string
  isLoading: boolean
  error?: string
  onOpenChange: (open: boolean) => void
  onOverride: () => void
}

/** Displays duplicate-invoice confirmation and override actions. */
export function DuplicateWarningModal({
  open,
  matchingInvoiceNumber,
  isLoading,
  error,
  onOpenChange,
  onOverride,
}: DuplicateWarningModalProps) {
  return (
    <Dialog
      open={open}
      onOpenChange={onOpenChange}
      title="Possible duplicate invoice"
      description={`A recent invoice (${matchingInvoiceNumber}) has the same client and total within seven days.`}
    >
      <div className="space-y-4">
        <Callout variant="warning" title="Review before proceeding">
          This invoice has not been saved. Confirm only if it is intentionally separate from the matching invoice.
        </Callout>
        {error && <Feedback type="error" message={error} />}
        <div className="flex justify-end gap-3">
          <Button variant="secondary" onClick={() => onOpenChange(false)}>Cancel</Button>
          <Button isLoading={isLoading} onClick={onOverride}>Create anyway</Button>
        </div>
      </div>
    </Dialog>
  )
}
