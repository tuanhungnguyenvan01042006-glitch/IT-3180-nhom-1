-- Preserve existing users by replacing the retired role with MANAGER.
UPDATE users SET auth_version = auth_version + 1
WHERE id IN (SELECT user_id FROM user_roles WHERE role_id IN (SELECT id FROM roles WHERE name = 'ACCOUNTANT'));

INSERT INTO user_roles (user_id, role_id)
SELECT old_role.user_id, manager.id
FROM user_roles old_role
JOIN roles retired ON retired.id = old_role.role_id AND retired.name = 'ACCOUNTANT'
JOIN roles manager ON manager.name = 'MANAGER'
WHERE NOT EXISTS (SELECT 1 FROM user_roles existing WHERE existing.user_id = old_role.user_id AND existing.role_id = manager.id);

DELETE FROM user_roles WHERE role_id IN (SELECT id FROM roles WHERE name = 'ACCOUNTANT');
DELETE FROM roles WHERE name = 'ACCOUNTANT';
