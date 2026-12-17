import csv
import boto3
from pathlib import Path

# AWS configuration
REGION = "eu-north-1"
TABLE_NAME = "weather-forecasts"

# Locate generated weather dataset
csv_file = (
    Path(__file__).resolve().parent.parent
    / "database"
    / "weather_forecasts.csv"
)

# Connect to DynamoDB
dynamodb = boto3.resource("dynamodb", region_name=REGION)
table = dynamodb.Table(TABLE_NAME)

# Load weather records
with csv_file.open(encoding="utf-8") as file:
    records = list(csv.DictReader(file))

# Validate dataset before uploading
assert len(records) == 2700

keys = {
    (row["location_id"], row["forecast_date"])
    for row in records
}

assert len(keys) == 2700

print("=" * 55)
print("DYNAMODB WEATHER DATA POPULATION")
print("=" * 55)
print(f"Region: {REGION}")
print(f"Table: {TABLE_NAME}")
print(f"Records to upload: {len(records)}")

# Batch upload
count = 0

with table.batch_writer(
    overwrite_by_pkeys=["location_id", "forecast_date"]
) as batch:

    for row in records:
        batch.put_item(
            Item={
                "location_id": int(row["location_id"]),
                "forecast_date": row["forecast_date"],
                "location": row["location"],
                "temperature": int(row["temperature"])
            }
        )

        count += 1

        if count % 300 == 0:
            print(f"Records processed: {count}")

print("=" * 55)
print(f"Records submitted successfully: {count}")
print("DynamoDB batch population completed.")
print("=" * 55)