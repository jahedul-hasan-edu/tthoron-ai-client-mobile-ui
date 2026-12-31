# Android Development Standards

## 1. Design System
- Always use existing design system components.
- Never hardcode colors, typography, spacing, or dimensions.
- Never introduce arbitrary UI styles.
- Reuse existing components before creating new ones.
- New reusable components must be added to the design-system module.

## 2. UI Development
- Follow Material 3 guidelines.
- Keep Composable functions focused and reusable.
- Keep business logic outside Composable functions.
- Use ViewModel for screen state management.
- Handle loading, success, empty, and error states.
- Support light and dark themes.

## 3. Architecture
- Follow MVVM and Clean Architecture.
- Maintain feature-based modularization.
- Keep data, domain, and presentation responsibilities separate.
- Use dependency injection through Hilt.
- Avoid unnecessary dependencies.

## 4. Code Quality
- Follow Kotlin coding conventions.
- Avoid duplicated logic.
- Avoid large Composable functions.
- Use immutable UI state wherever practical.
- Handle lifecycle-aware state collection.
- Do not introduce unnecessary abstractions.

## 5. Testing
- Add unit tests for business logic.
- Add UI tests for important interactions.
- Update screenshot tests when intentional UI changes occur.
- Never update screenshot baselines just to hide unexpected regressions.

## 6. Before Completing Any Task
- Run formatting and lint checks.
- Run relevant unit and UI tests.
- Check existing components before introducing new ones.
- Explain any new dependency or architecture change.
- Never modify unrelated screens or components.
