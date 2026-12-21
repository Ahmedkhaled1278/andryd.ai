# Permission model

The initial policy classifies operations as:
- READ_ONLY: safe read operations; allowed by default.
- LOW: low-impact operations; allowed by default.
- SENSITIVE: user data transmission, destructive changes, or consequential actions;
  require explicit confirmation.
- PROHIBITED: bypassing platform security or unauthorized access; denied.

This is a policy contract only. Android runtime permissions and special access
settings must be requested by concrete feature modules when those features are added.
