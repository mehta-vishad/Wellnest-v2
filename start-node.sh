#!/bin/bash

# WellNest Node Startup Scripts

echo "WellNest Distributed AI Assistant"
echo "================================="

# Check if .env file exists
if [ -f .env ]; then
    echo "Found .env file - API key will be loaded automatically"
else
    # Check for OpenAI API key in environment
    if [ -z "$OPENAI_API_KEY" ]; then
        echo "Error: OPENAI_API_KEY not found in .env file or environment variables"
        echo "Please create a .env file with: OPENAI_API_KEY=your_api_key_here"
        exit 1
    fi
fi

# Function to start wellness node
start_wellness() {
    echo "Starting Wellness Node on port 25251..."
    mvn exec:java -Dexec.mainClass="com.wellnest.WellNestApplication" -Dexec.args="wellness-node 25251"
}

# Function to start productivity node
start_productivity() {
    echo "Starting Productivity Node on port 25252..."
    mvn exec:java -Dexec.mainClass="com.wellnest.WellNestApplication" -Dexec.args="productivity-node 25252"
}

# Parse command line arguments
case "$1" in
    wellness)
        start_wellness
        ;;
    productivity)
        start_productivity
        ;;
    *)
        echo "Usage: $0 {wellness|productivity}"
        echo ""
        echo "Examples:"
        echo "  $0 wellness      # Start wellness node"
        echo "  $0 productivity  # Start productivity node"
        echo ""
        echo "Note: Set OPENAI_API_KEY environment variable first"
        exit 1
        ;;
esac
