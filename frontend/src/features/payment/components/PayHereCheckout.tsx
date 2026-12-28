import { useState } from 'react'
import { Button, Feedback } from '../../../components/ui'
import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'

interface CheckoutResponse {
    orderId: string
    merchantId: string
    checkoutUrl: string
    returnUrl: string
    cancelUrl: string
    notifyUrl: string
    items: string
    amount: number
    currency: string
    hash: string
    firstName: string
    lastName: string
    email: string
    phone: string
    address: string
}

interface StatusResponse {
    orderId: string
    invoiceId: number
    amount: number
    currency: string
    status: string
    paymentId: number | null
}

interface Props {
    invoiceId: number
}

export function PayHereCheckout({ invoiceId }: Props) {
    const storageKey = `olgax-payhere-order-${invoiceId}`

    const [orderId, setOrderId] = useState(
        () => sessionStorage.getItem(storageKey) ?? ''
    )

    const [checkout, setCheckout] =
        useState<CheckoutResponse | null>(null)

    const [firstName, setFirstName] = useState('')
    const [lastName, setLastName] = useState('')
    const [email, setEmail] = useState('')
    const [phone, setPhone] = useState('')
    const [address, setAddress] = useState('')
    const [city, setCity] = useState('')
    const [country, setCountry] = useState('Sri Lanka')

    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')
    const [success, setSuccess] = useState(false)

    const prepareCheckout = async () => {
        setLoading(true)
        setError('')
        setMessage('')

        try {
            const { data } = await api.post<CheckoutResponse>(
                `/payhere/checkout/${invoiceId}`
            )
            setCheckout(data)
            setFirstName(data.firstName ?? '')
            setLastName(data.lastName ?? '')
            setEmail(data.email ?? '')
            setPhone(data.phone ?? '')
            setAddress(data.address ?? '')
        } catch (requestError: unknown) {
            setError(billingErrorMessage(requestError))
        } finally {
            setLoading(false)
        }
    }

    const redirectToPayHere = () => {
        if (!checkout) return

        setError('')

        if (
            !firstName.trim() ||
            !lastName.trim() ||
            !email.trim() ||
            !phone.trim() ||
            !address.trim() ||
            !city.trim() ||
            !country.trim()
        ) {
            setError('Please complete all billing details.')
            return
        }

        if (
            checkout.checkoutUrl !==
            'https://sandbox.payhere.lk/pay/checkout'
        ) {
            setError('Invalid sandbox checkout URL.')
            return
        }

        const fields: Record<string, string> = {
            merchant_id: checkout.merchantId,
            return_url: checkout.returnUrl,
            cancel_url: checkout.cancelUrl,
            notify_url: checkout.notifyUrl,
            order_id: checkout.orderId,
            items: checkout.items,
            amount: Number(checkout.amount).toFixed(2),
            currency: checkout.currency,
            hash: checkout.hash,
            first_name: firstName.trim(),
            last_name: lastName.trim(),
            email: email.trim(),
            phone: phone.trim(),
            address: address.trim(),
            city: city.trim(),
            country: country.trim(),
        }

        sessionStorage.setItem(
            storageKey,
            checkout.orderId
        )

        setOrderId(checkout.orderId)

        const form = document.createElement('form')

        form.method = 'POST'
        form.action = checkout.checkoutUrl

        Object.entries(fields).forEach(([name, value]) => {
            const input = document.createElement('input')

            input.type = 'hidden'
            input.name = name
            input.value = value

            form.appendChild(input)
        })

        document.body.appendChild(form)
        form.submit()
    }

    const checkStatus = async () => {
        if (!orderId) return

        setLoading(true)
        setError('')
        setMessage('')
        setSuccess(false)

        try {
            const { data } = await api.get<StatusResponse>(
                `/payhere/status/${encodeURIComponent(orderId)}`
            )

            if (data.status === 'SUCCESS') {
                setSuccess(true)
                setMessage(
                    'Payment verified successfully. Refresh to update your invoice.'
                )
            } else if (data.status === 'PENDING') {
                setMessage(
                    'Payment verification is pending. Please check again shortly.'
                )
            } else if (
                data.status === 'RECONCILIATION_REQUIRED'
            ) {
                setError(
                    'Payment requires administrator verification. Do not pay again.'
                )
            } else {
                setMessage(`Payment status: ${data.status}`)
            }
        } catch (requestError: unknown) {
            setError(billingErrorMessage(requestError))
        } finally {
            setLoading(false)
        }
    }

    const inputClass =
        'w-full rounded-input border border-border bg-surface px-3 py-2 text-sm'

    return (
        <div className="space-y-2">

            {!orderId && !success && (
                <Button
                    variant="secondary"
                    className="h-9 px-3"
                    isLoading={loading}
                    onClick={() => void prepareCheckout()}
                >
                    PayHere Sandbox
                </Button>
            )}

            {checkout && (
                <div className="space-y-2 rounded-lg border border-border p-3">

                    <p className="text-sm font-semibold">
                        PayHere sandbox checkout
                    </p>

                    <p className="text-sm">
                        Amount: {checkout.currency}{' '}
                        {Number(checkout.amount).toFixed(2)}
                    </p>

                    <input
                        className={inputClass}
                        placeholder="First name"
                        value={firstName}
                        onChange={(e) => setFirstName(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        placeholder="Last name"
                        value={lastName}
                        onChange={(e) => setLastName(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        type="email"
                        placeholder="Email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        placeholder="Phone"
                        value={phone}
                        onChange={(e) => setPhone(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        placeholder="Address"
                        value={address}
                        onChange={(e) => setAddress(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        placeholder="City"
                        value={city}
                        onChange={(e) => setCity(e.target.value)}
                    />

                    <input
                        className={inputClass}
                        placeholder="Country"
                        value={country}
                        onChange={(e) => setCountry(e.target.value)}
                    />

                    <Button onClick={redirectToPayHere}>
                        Continue to PayHere
                    </Button>

                    <Button
                        variant="secondary"
                        onClick={() => setCheckout(null)}
                    >
                        Cancel
                    </Button>
                </div>
            )}

            {orderId && (
                <Button
                    variant="secondary"
                    className="h-9 px-3"
                    isLoading={loading}
                    onClick={() => void checkStatus()}
                >
                    Check payment status
                </Button>
            )}

            {success && (
                <Button onClick={() => window.location.reload()}>
                    Refresh invoice
                </Button>
            )}

            {error && (
                <Feedback type="error" message={error} />
            )}

            {message && (
                <p className="text-sm font-medium">
                    {message}
                </p>
            )}

        </div>
    )
}
