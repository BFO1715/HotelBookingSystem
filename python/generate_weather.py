import numpy as np
import pandas as pd
from pathlib import Path
from datetime import date

# Configuration
RANDOM_SEED = 42
FORECAST_DAYS = 90
MIN_TEMP = -5
MAX_TEMP = 30

rng = np.random.default_rng(RANDOM_SEED)

# Database directory
database_dir = Path(__file__).resolve().parent.parent / "database"

# Read existing conference room locations
rooms = pd.read_csv(database_dir / "rooms.csv")

# Match existing PostgreSQL location IDs
rooms["location_id"] = range(1, len(rooms) + 1)

# Generate 90 forecast dates
dates = pd.date_range(
    start=date.today(),
    periods=FORECAST_DAYS,
    freq="D"
)

# Generate synthetic weather records
records = []

for _, room in rooms.iterrows():
    for forecast_date in dates:
        temperature = int(
            rng.integers(MIN_TEMP, MAX_TEMP + 1)
        )

        records.append({
            "location_id": int(room["location_id"]),
            "location": room["location"],
            "forecast_date": forecast_date.strftime("%Y-%m-%d"),
            "temperature": temperature
        })

# Create Pandas DataFrame
weather = pd.DataFrame(records)

# Validate generated dataset
assert len(weather) == 2700
assert weather["location_id"].nunique() == 30
assert weather["forecast_date"].nunique() == 90
assert not weather.isnull().any().any()

assert not weather.duplicated(
    subset=["location_id", "forecast_date"]
).any()

assert weather["temperature"].between(
    MIN_TEMP, MAX_TEMP
).all()

assert weather.groupby("location_id").size().eq(90).all()

# Export dataset
output_file = database_dir / "weather_forecasts.csv"
weather.to_csv(output_file, index=False)

# Display validation results
print("=" * 55)
print("SYNTHETIC WEATHER DATA GENERATION")
print("=" * 55)
print(f"Random seed:          {RANDOM_SEED}")
print(f"Locations:            {weather['location_id'].nunique()}")
print(f"Forecast days:        {FORECAST_DAYS}")
print(f"Total records:        {len(weather)}")
print(f"Minimum temperature:  {weather['temperature'].min()} C")
print(f"Maximum temperature:  {weather['temperature'].max()} C")
print(f"Average temperature:  {weather['temperature'].mean():.2f} C")
print(f"Missing values:       {weather.isnull().sum().sum()}")
print(f"Duplicate records:    {weather.duplicated(['location_id', 'forecast_date']).sum()}")
print(f"First forecast date:  {weather['forecast_date'].min()}")
print(f"Last forecast date:   {weather['forecast_date'].max()}")
print("=" * 55)
print("Sample weather records:")
print(weather.head(10).to_string(index=False))
print("=" * 55)
print(f"CSV created: {output_file.name}")
print("Data generation and validation successful.")