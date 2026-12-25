set shell := ["bash", "-uc"]
set windows-shell := ["C:/Program Files/Git/bin/bash.exe", "-uc"]

# Run the backend Spring server
[working-directory: 'backend']
run *args:
  bash ./mvnw spring-boot:run {{args}}

# Builds and installs Spring backend
[working-directory: 'backend']
backend-install *args:
  bash ./mvnw install -DskipTests=true {{args}}

# Run backend formatter (check only)
[working-directory: 'backend']
spotless *args:
  bash ./mvnw spotless:check {{args}}

# Run backend formatter (check & write)
[working-directory: 'backend']
spotless-fix *args:
  bash ./mvnw spotless:apply {{args}}

# Run backend tests
[working-directory: 'backend']
test *args:
  bash ./mvnw test {{args}}
