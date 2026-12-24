-- Remove the retired evidence submission/review workflow, including stored images.
-- Financial receipts and their adjustment audit remain in payments/payment_adjustments.
DROP TABLE payment_claims;
